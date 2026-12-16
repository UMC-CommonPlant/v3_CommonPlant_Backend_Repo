package com.commonplant.garden.image.storage;

import com.commonplant.garden.common.config.GarageProperties;
import com.commonplant.garden.common.exception.BusinessException;
import com.commonplant.garden.image.exception.ImageErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class GarageImageStorageTest {

    private static final String KEY = "images/users/nano/a.png";
    private static final MockMultipartFile IMAGE =
            new MockMultipartFile("image", "a.png", "image/png", new byte[]{1, 2, 3});

    @Mock private S3Client garageClient;
    private GarageImageStorage storage;

    @BeforeEach
    void setUp() {
        storage = new GarageImageStorage(garageClient, new GarageProperties(
                null, null, "key", "secret", "test-bucket", null, "http://localhost:3902/", null));
    }

    @Test
    void uploadPutsObjectWithMetadata() {
        storage.upload(KEY, "image/png", IMAGE);

        ArgumentCaptor<PutObjectRequest> captor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(garageClient).putObject(captor.capture(), any(RequestBody.class));
        PutObjectRequest request = captor.getValue();
        assertThat(request.bucket()).isEqualTo("test-bucket");
        assertThat(request.key()).isEqualTo(KEY);
        assertThat(request.contentType()).isEqualTo("image/png");
        assertThat(request.contentLength()).isEqualTo(3);
        assertThat(request.cacheControl()).isEqualTo("public, max-age=31536000, immutable");
    }

    @Test
    void deleteRemovesObject() {
        storage.delete(KEY);

        ArgumentCaptor<DeleteObjectRequest> captor = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(garageClient).deleteObject(captor.capture());
        assertThat(captor.getValue().bucket()).isEqualTo("test-bucket");
        assertThat(captor.getValue().key()).isEqualTo(KEY);
    }

    @Test
    void convertsSdkErrors() {
        given(garageClient.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .willThrow(SdkClientException.create("down"));
        given(garageClient.deleteObject(any(DeleteObjectRequest.class))).willThrow(SdkClientException.create("down"));

        assertThatThrownBy(() -> storage.upload(KEY, "image/png", IMAGE))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ImageErrorCode.IMAGE_UPLOAD_FAILED);
        assertThatThrownBy(() -> storage.delete(KEY))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ImageErrorCode.IMAGE_DELETE_FAILED);
    }

    @Test
    void createsPublicUrl() {
        assertThat(storage.getPublicUrl(KEY)).isEqualTo("http://localhost:3902/" + KEY);
    }
}
