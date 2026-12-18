package com.commonplant.garden.plant.service;

import com.commonplant.garden.common.exception.BusinessException;
import com.commonplant.garden.memo.service.MemoCleaner;
import com.commonplant.garden.plant.dto.PlantRequest;
import com.commonplant.garden.plant.dto.PlantResponse;
import com.commonplant.garden.plant.entity.Plant;
import com.commonplant.garden.plant.entity.PlantRepository;
import com.commonplant.garden.plant.exception.PlantErrorCode;
import com.commonplant.garden.place.entity.Place;
import com.commonplant.garden.place.service.PlaceService;
import com.commonplant.garden.image.service.ImageService;
import com.commonplant.garden.image.service.ImagePath;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlantServiceImpl implements PlantService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 50;

    private final PlantRepository plantRepository;
    private final PlaceService placeService;
    private final ImageService imageService;
    private final MemoCleaner memoCleaner;

    @Override
    @Transactional
    public PlantResponse.DeleteResponse deletePlant(String nanoId, String placeCode, Long plantId) {
        Plant plant = findAccessiblePlant(nanoId, placeCode, plantId);
        Long deletedPlantId = plant.getPlantIdx();

        // DB 에서 함께 지워지지 않으므로 메모와 사진을 먼저 정리한다.
        memoCleaner.deleteAllByPlantIds(nanoId, List.of(deletedPlantId));
        imageService.deleteImage(nanoId, plant.getImageKey());
        plantRepository.delete(plant);

        return PlantResponse.DeleteResponse.of(deletedPlantId);
    }

    @Override
    public PlantResponse.EditInfoResponse getPlantEditInfo(String nanoId, Long plantId) {
        Plant plant = findAccessiblePlant(nanoId, plantId);
        return PlantResponse.EditInfoResponse.of(plant, imageService.getImageUrl(plant.getImageKey()));
    }

    @Override
    @Transactional
    public PlantResponse.EditInfoResponse updatePlant(
            String nanoId,
            String placeCode,
            Long plantId,
            PlantRequest.UpdateRequest request,
            MultipartFile image
    ) {
        Plant plant = findAccessiblePlant(nanoId, placeCode, plantId);
        validateUpdateRequest(plant, request, image);
        String imageKey = imageService.updateImage(
                nanoId,
                ImagePath.plant(placeCode, plantId),
                plant.getImageKey(),
                request == null ? null : request.getImageKey(),
                image,
                PlantErrorCode.INVALID_IMAGE_KEY
        );

        plant.updateProfile(
                request == null ? null : request.getNickname(),
                request == null ? null : request.getLastWateredDate()
        );
        plant.updateImageKey(imageKey);

        return PlantResponse.EditInfoResponse.of(plant, imageService.getImageUrl(plant.getImageKey()));
    }

    @Override
    public PlantResponse.DetailResponse getPlant(String nanoId, Long plantId) {
        Plant plant = findAccessiblePlant(nanoId, plantId);
        Place place = placeService.getPlaceById(plant.getPlaceId());

        String memo = findPlantMemo(plant.getPlantIdx());
        return PlantResponse.DetailResponse.of(plant, memo, place.getName(), imageService.getImageUrl(plant.getImageKey()));
    }

    @Override
    public PlantResponse.PlantListResponse getPlants(String nanoId, int page, int size) {
        List<Long> placeIds = findAccessiblePlaceIds(nanoId);
        int normalizedPage = normalizePage(page);
        int normalizedSize = normalizeSize(size);
        if (placeIds.isEmpty()) {
            return PlantResponse.PlantListResponse.builder()
                    .content(PlantResponse.PlantPageContent.builder()
                            .items(List.of())
                            .totalCount(0)
                            .page(normalizedPage)
                            .size(normalizedSize)
                            .build())
                    .build();
        }

        Page<Plant> plants = plantRepository.findAllByPlaceIdInOrderByPlantIdxDesc(
                placeIds,
                PageRequest.of(normalizedPage, normalizedSize)
        );

        return PlantResponse.PlantListResponse.builder()
                .content(PlantResponse.PlantPageContent.builder()
                        .items(plants.getContent().stream()
                                .map(plant -> PlantResponse.PlantSummary.of(plant, imageService.getImageUrl(plant.getImageKey())))
                                .toList())
                        .totalCount(plants.getTotalElements())
                        .page(normalizedPage)
                        .size(normalizedSize)
                        .build())
                .build();
    }

    @Override
    public List<PlantResponse.PlantSummary> getPlantsByPlace(String nanoId, String placeCode) {
        Place place = findAccessiblePlace(nanoId, placeCode);

        return plantRepository.findAllByPlaceIdOrderByPlantIdxDesc(place.getPlaceIdx())
                .stream()
                .map(plant -> PlantResponse.PlantSummary.of(plant, imageService.getImageUrl(plant.getImageKey())))
                .toList();
    }

    @Override
    public List<Long> getPlantIdsByPlace(String nanoId, String placeCode) {
        Place place = findAccessiblePlace(nanoId, placeCode);
        return plantRepository.findPlantIdsByPlaceIdOrderByPlantIdxDesc(place.getPlaceIdx());
    }

    @Override
    @Transactional
    public PlantResponse.CreateResponse createPlant(
            String nanoId,
            PlantRequest.CreateRequest request,
            MultipartFile image
    ) {
        Place place = findAccessiblePlace(nanoId, request.getPlaceCode());

        // 이미지 경로에 plantId 가 들어가므로 식물을 먼저 저장한다.
        Plant plant = plantRepository.save(Plant.builder()
                .placeId(place.getPlaceIdx())
                .scientificNameKo(request.getScientificNameKo())
                .scientificNameEn(request.getScientificNameEn())
                .nickname(request.getNickname())
                .lastWateredDate(request.getLastWateredDate())
                .description(request.getDescription())
                .build());
        plant.updateImageKey(imageService.uploadImage(
                nanoId, ImagePath.plant(place.getCode(), plant.getPlantIdx()), image));

        return PlantResponse.CreateResponse.from(plant);
    }

    /** 장소를 조회하고 사용자가 그 장소의 멤버인지 확인한다. */
    private Place findAccessiblePlace(String nanoId, String placeCode) {
        Place place = placeService.getPlaceByCode(placeCode);
        placeService.belongUserOnPlace(nanoId, placeCode);
        return place;
    }

    private void validatePlantBelongsToPlace(Plant plant, Long placeId) {
        if (!plant.getPlaceId().equals(placeId)) {
            throw new BusinessException(PlantErrorCode.PLANT_NOT_FOUND);
        }
    }

    private void validateUpdateRequest(Plant plant, PlantRequest.UpdateRequest request, MultipartFile image) {
        if (!StringUtils.hasText(plant.getImageKey()) && request == null && isEmptyFile(image)) {
            throw new BusinessException(PlantErrorCode.NO_FIELDS_TO_UPDATE);
        }

        if (request != null && request.getNickname() != null && !StringUtils.hasText(request.getNickname())) {
            throw new BusinessException(PlantErrorCode.INVALID_NICKNAME);
        }
    }

    private boolean isEmptyFile(MultipartFile image) {
        return image == null || image.isEmpty();
    }

    /** 장소 코드로 조회. 다른 장소의 식물이면 PLANT_NOT_FOUND */
    private Plant findAccessiblePlant(String nanoId, String placeCode, Long plantId) {
        Place place = findAccessiblePlace(nanoId, placeCode);
        return findPlantBelongsToPlace(place.getPlaceIdx(), plantId);
    }

    @Override
    public Plant getAccessiblePlant(String nanoId, Long plantId) {
        return findAccessiblePlant(nanoId, plantId);
    }

    /** 식물 ID 로만 조회. 사용자가 속하지 않은 장소의 식물이면 PLACE_ACCESS_DENIED */
    private Plant findAccessiblePlant(String nanoId, Long plantId) {
        Plant plant = plantRepository.findById(plantId)
                .orElseThrow(() -> new BusinessException(PlantErrorCode.PLANT_NOT_FOUND));
        if (!findAccessiblePlaceIds(nanoId).contains(plant.getPlaceId())) {
            throw new BusinessException(PlantErrorCode.PLACE_ACCESS_DENIED);
        }
        return plant;
    }

    private Plant findPlantBelongsToPlace(Long placeId, Long plantId) {
        Plant plant = plantRepository.findById(plantId)
                .orElseThrow(() -> new BusinessException(PlantErrorCode.PLANT_NOT_FOUND));
        validatePlantBelongsToPlace(plant, placeId);
        return plant;
    }

    private List<Long> findAccessiblePlaceIds(String nanoId) {
        return placeService.getPlaceIdsByUser(nanoId);
    }

    private String findPlantMemo(Long plantId) {
        // 메모는 GET /memo/{plantId} 로 조회한다. 장소 조회가 식물마다 이 메서드를 호출하므로 여기서 조회하지 않는다.
        return null;
    }

    private int normalizePage(int page) {
        return Math.max(page, 0);
    }

    private int normalizeSize(int size) {
        if (size < 1) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
