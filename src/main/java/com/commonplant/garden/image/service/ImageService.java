package com.commonplant.garden.image.service;

import com.commonplant.garden.common.exception.ErrorCode;
import org.springframework.web.multipart.MultipartFile;

/**
 * 도메인 이미지 처리. 저장 위치는 {@link ImagePath} 로 지정하고, 각 도메인은 반환된 이미지 key 만 저장한다.
 */
public interface ImageService {

    /** 공개 URL 을 반환한다. key 가 없거나 images 테이블에 없는 key 이면 null */
    String getImageUrl(String imageKey);

    /** 이미지를 업로드하고 key 를 반환한다. 파일이 없으면 null */
    String uploadImage(String nanoId, ImagePath imagePath, MultipartFile image);

    /** 새 파일이 있으면 교체(기존 이미지가 없으면 추가)하고, 없으면 기존 key 를 그대로 반환한다. */
    String replaceImage(String nanoId, ImagePath imagePath, String existingImageKey, MultipartFile image);

    /**
     * 수정 요청에 따라 이미지를 교체·유지·삭제하고, 최종 key 를 반환한다.
     * <ul>
     *     <li>새 파일이 있으면 교체 또는 추가</li>
     *     <li>새 파일이 없고 requestedImageKey 가 기존 key 와 같으면 유지</li>
     *     <li>새 파일도 requestedImageKey 도 없으면 삭제 후 null 반환</li>
     * </ul>
     *
     * @param invalidKeyError requestedImageKey 가 기존 key 와 다를 때 사용할 호출 도메인의 에러코드
     */
    String updateImage(
            String nanoId,
            ImagePath imagePath,
            String existingImageKey,
            String requestedImageKey,
            MultipartFile image,
            ErrorCode invalidKeyError
    );

    /** 이미지를 삭제한다. key 가 없으면 아무 일도 하지 않으며, 저장소 객체는 커밋 이후에 삭제된다. */
    void deleteImage(String nanoId, String imageKey);
}
