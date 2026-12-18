package com.commonplant.garden.image.storage;

import org.springframework.web.multipart.MultipartFile;

/**
 * 이미지 파일을 보관하는 외부 저장소. 저장소를 바꿀 때는 이 인터페이스의 구현체만 교체한다.
 */
public interface ImageStorage {

    /** 이미지를 업로드한다. 실패하면 IMAGE_UPLOAD_FAILED 예외를 던진다. */
    void upload(String imageKey, String contentType, MultipartFile image);

    /** 이미지를 삭제한다. 실패하면 IMAGE_DELETE_FAILED 예외를 던진다. */
    void delete(String imageKey);

    /** 만료되지 않는 공개 URL 을 만든다. 파일이 실제로 있는지는 확인하지 않는다. */
    String getPublicUrl(String imageKey);
}
