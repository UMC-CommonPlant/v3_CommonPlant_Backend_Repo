package com.commonplant.garden.s3.service;

import com.commonplant.garden.image.service.ImagePath;
import com.commonplant.garden.image.service.ImageService;
import com.commonplant.garden.s3.dto.S3Response;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Place 도메인이 {@link ImageService} 로 옮길 때까지 유지하는 연결용 서비스.
 * 저장 경로와 동작은 기존과 같다. 새 코드에서는 ImageService 를 사용하고, Place 전환 후 S3Response 와 함께 삭제한다.
 */
@Service
@RequiredArgsConstructor
public class S3Service {

    private final ImageService imageService;

    public String getImageUrl(String key) {
        return imageService.getImageUrl(key);
    }

    /** 기존 경로(images/{nanoId})에 저장한다. */
    public S3Response.ImageInfo uploadImage(String nanoId, MultipartFile image) {
        return toImageInfo(imageService.uploadImage(nanoId, new ImagePath("images/" + nanoId), image));
    }

    /** 기존 이미지와 같은 경로에 새 파일을 저장한다. */
    public S3Response.ImageInfo updateImage(String nanoId, String key, MultipartFile image) {
        ImagePath currentPath = new ImagePath(key.substring(0, key.lastIndexOf('/')));
        return toImageInfo(imageService.replaceImage(nanoId, currentPath, key, image));
    }

    public void deleteImage(String nanoId, String key) {
        imageService.deleteImage(nanoId, key);
    }

    private S3Response.ImageInfo toImageInfo(String key) {
        return S3Response.ImageInfo.builder().key(key).build();
    }
}
