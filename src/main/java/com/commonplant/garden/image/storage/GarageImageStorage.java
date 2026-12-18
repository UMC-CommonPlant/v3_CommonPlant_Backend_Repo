package com.commonplant.garden.image.storage;

import com.commonplant.garden.common.config.GarageProperties;
import com.commonplant.garden.common.exception.BusinessException;
import com.commonplant.garden.image.exception.ImageErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.InputStream;

/** Garage(S3 호환) 저장소 구현 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GarageImageStorage implements ImageStorage {

    // 교체할 때마다 key 가 새로 만들어지므로 1년 동안 캐시해도 이전 사진이 보이지 않는다.
    private static final String PUBLIC_CACHE_CONTROL = "public, max-age=31536000, immutable";

    private final S3Client garageClient;
    private final GarageProperties garageProperties;

    @Override
    public void upload(String imageKey, String contentType, MultipartFile image) {
        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(garageProperties.bucketName())
                .key(imageKey)
                .contentType(contentType)
                .contentLength(image.getSize())
                .cacheControl(PUBLIC_CACHE_CONTROL)
                .build();

        try (InputStream inputStream = image.getInputStream()) {
            garageClient.putObject(putObjectRequest, RequestBody.fromInputStream(inputStream, image.getSize()));
        } catch (IOException | SdkException e) {
            log.error("Failed to upload Garage image: key={}", imageKey, e);
            throw new BusinessException(ImageErrorCode.IMAGE_UPLOAD_FAILED);
        }
    }

    @Override
    public void delete(String imageKey) {
        try {
            garageClient.deleteObject(DeleteObjectRequest.builder()
                    .bucket(garageProperties.bucketName())
                    .key(imageKey)
                    .build());
        } catch (SdkException e) {
            log.error("Failed to delete Garage image: key={}", imageKey, e);
            throw new BusinessException(ImageErrorCode.IMAGE_DELETE_FAILED);
        }
    }

    @Override
    public String getPublicUrl(String imageKey) {
        return garageProperties.publicBaseUrl() + "/" + imageKey;
    }
}
