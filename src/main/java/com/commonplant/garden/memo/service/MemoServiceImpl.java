package com.commonplant.garden.memo.service;

import com.commonplant.garden.common.exception.BusinessException;
import com.commonplant.garden.memo.dto.MemoRequest;
import com.commonplant.garden.memo.dto.MemoResponse;
import com.commonplant.garden.memo.entity.Memo;
import com.commonplant.garden.memo.exception.MemoErrorCode;
import com.commonplant.garden.memo.repository.MemoRepository;
import com.commonplant.garden.place.service.PlaceService;
import com.commonplant.garden.plant.entity.Plant;
import com.commonplant.garden.plant.service.PlantService;
import com.commonplant.garden.image.service.ImageService;
import com.commonplant.garden.image.service.ImagePath;
import com.commonplant.garden.user.entity.User;
import com.commonplant.garden.user.service.UserServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemoServiceImpl implements MemoService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 50;

    private final MemoRepository memoRepository;
    private final PlantService plantService;
    private final PlaceService placeService;
    private final UserServiceImpl userService;
    private final ImageService imageService;

    @Override
    @Transactional
    public MemoResponse.CreateResponse createMemo(
            String nanoId,
            Long plantId,
            MemoRequest.CreateRequest request,
            MultipartFile image
    ) {
        User writer = userService.findActiveUserByNanoId(nanoId);
        Plant plant = plantService.getAccessiblePlant(nanoId, plantId);

        // 이미지 경로에 memoId 가 들어가므로 메모를 먼저 저장한다.
        Memo memo = memoRepository.save(Memo.builder()
                .plantId(plant.getPlantIdx())
                .writer(writer)
                .content(request.getContent())
                .build());
        memo.updateImageKey(imageService.uploadImage(nanoId, imagePath(plant, memo), image));

        return MemoResponse.CreateResponse.from(memo);
    }

    @Override
    public MemoResponse.MemoListResponse getMemos(String nanoId, Long plantId, int page, int size) {
        plantService.getAccessiblePlant(nanoId, plantId);

        Page<Memo> memos = memoRepository.findAllByPlantIdOrderByMemoIdxDesc(
                plantId,
                PageRequest.of(Math.max(page, 0), normalizeSize(size))
        );

        return MemoResponse.MemoListResponse.builder()
                .items(memos.getContent().stream().map(memo -> toResponse(nanoId, memo)).toList())
                .totalCount(memos.getTotalElements())
                .page(memos.getNumber())
                .size(memos.getSize())
                .build();
    }

    @Override
    public MemoResponse.DetailResponse getMemo(String nanoId, Long plantId, Long memoId) {
        plantService.getAccessiblePlant(nanoId, plantId);
        return toResponse(nanoId, findMemo(plantId, memoId));
    }

    @Override
    @Transactional
    public MemoResponse.DetailResponse updateMemo(
            String nanoId,
            Long plantId,
            Long memoId,
            MemoRequest.UpdateRequest request,
            MultipartFile image
    ) {
        Plant plant = plantService.getAccessiblePlant(nanoId, plantId);
        Memo memo = findMemo(plantId, memoId);
        validateWriter(nanoId, memo);

        memo.updateContent(request.getContent());
        memo.updateImageKey(imageService.updateImage(
                nanoId,
                imagePath(plant, memo),
                memo.getImageKey(),
                request.getImageKey(),
                image,
                MemoErrorCode.INVALID_IMAGE_KEY
        ));

        return toResponse(nanoId, memo);
    }

    @Override
    @Transactional
    public void deleteMemo(String nanoId, Long plantId, Long memoId) {
        plantService.getAccessiblePlant(nanoId, plantId);
        Memo memo = findMemo(plantId, memoId);
        validateWriter(nanoId, memo);

        imageService.deleteImage(nanoId, memo.getImageKey());
        memoRepository.delete(memo);
    }

    // ── private helper ──────────────────────────────────────────────
    private Memo findMemo(Long plantId, Long memoId) {
        return memoRepository.findByMemoIdxAndPlantId(memoId, plantId)
                .orElseThrow(() -> new BusinessException(MemoErrorCode.MEMO_NOT_FOUND));
    }

    private void validateWriter(String nanoId, Memo memo) {
        if (!memo.isWrittenBy(nanoId)) {
            throw new BusinessException(MemoErrorCode.MEMO_UNAUTHORIZED);
        }
    }

    /** 저장 경로: images/places/{placeCode}/plants/{plantId}/memos/{memoId} */
    private ImagePath imagePath(Plant plant, Memo memo) {
        String placeCode = placeService.getPlaceById(plant.getPlaceId()).getCode();
        return ImagePath.memo(placeCode, plant.getPlantIdx(), memo.getMemoIdx());
    }

    /** 조회한 사용자의 nanoId 로 본인 메모 여부(mine)를 채운다. */
    private MemoResponse.DetailResponse toResponse(String nanoId, Memo memo) {
        return MemoResponse.DetailResponse.of(memo, nanoId,
                imageService.getImageUrl(memo.getImageKey()),
                imageService.getImageUrl(memo.getWriter().getImgUrl()));
    }

    private int normalizeSize(int size) {
        return size < 1 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
    }
}
