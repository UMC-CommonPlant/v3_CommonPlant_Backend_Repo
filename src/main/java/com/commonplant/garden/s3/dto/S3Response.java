package com.commonplant.garden.s3.dto;

import lombok.Builder;
import lombok.Getter;

/** Place 가 사용하는 {@link com.commonplant.garden.s3.service.S3Service} 의 응답. S3Service 와 함께 삭제한다. */
public class S3Response {

    @Getter
    @Builder
    public static class ImageInfo {
        private String key;
    }
}
