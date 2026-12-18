package com.commonplant.garden.plant.service;

import com.commonplant.garden.plant.dto.PlantRequest;
import com.commonplant.garden.plant.dto.PlantResponse;
import com.commonplant.garden.plant.entity.Plant;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface PlantService {
    /** 식물 삭제. 식물 사진과 메모(사진 포함)도 함께 삭제한다. */
    PlantResponse.DeleteResponse deletePlant(String nanoId, String placeCode, Long plantId);

    PlantResponse.EditInfoResponse getPlantEditInfo(String nanoId, Long plantId);

    /** 식물 수정. 새 이미지도 기존 imageKey 도 보내지 않으면 사진이 삭제된다. */
    PlantResponse.EditInfoResponse updatePlant(
            String nanoId,
            String placeCode,
            Long plantId,
            PlantRequest.UpdateRequest request,
            MultipartFile image
    );

    PlantResponse.DetailResponse getPlant(String nanoId, Long plantId);

    PlantResponse.PlantListResponse getPlants(String nanoId, int page, int size);

    List<PlantResponse.PlantSummary> getPlantsByPlace(String nanoId, String placeCode);

    List<Long> getPlantIdsByPlace(String nanoId, String placeCode);

    /** 식물 등록. 이미지는 선택 */
    PlantResponse.CreateResponse createPlant(String nanoId, PlantRequest.CreateRequest request, MultipartFile image);

    /** 사용자가 속한 장소의 식물만 반환한다. 다른 도메인에서 식물 접근 권한을 확인할 때 사용한다. */
    Plant getAccessiblePlant(String nanoId, Long plantId);
}
