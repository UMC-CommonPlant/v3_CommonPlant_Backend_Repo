package com.commonplant.garden.image.service;

import com.commonplant.garden.common.config.GarageProperties;
import com.commonplant.garden.common.exception.BusinessException;
import com.commonplant.garden.common.exception.ErrorCode;
import com.commonplant.garden.s3.entity.Image;
import com.commonplant.garden.s3.entity.ImageRepository;
import com.commonplant.garden.image.exception.ImageErrorCode;
import com.commonplant.garden.image.storage.ImageStorage;
import com.commonplant.garden.user.entity.User;
import com.commonplant.garden.user.entity.UserRepository;
import com.commonplant.garden.user.enums.Provider;
import com.commonplant.garden.user.enums.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImageServiceImplTest {

    private static final String NANO_ID = "user-nano-id";
    private static final ErrorCode INVALID_KEY = ImageErrorCode.INVALID_IMAGE_KEY;
    private static final String EXISTING_IMAGE_KEY = "images/user-nano-id/original.png";

    @Mock
    private ImageStorage imageStorage;

    @Mock
    private ImageRepository imageRepository;

    @Mock
    private UserRepository userRepository;

    private ImageServiceImpl imageService;

    @BeforeEach
    void setUp() {
        GarageProperties properties = new GarageProperties(
                "http://localhost:3900",
                "garage",
                "test-access-key",
                "test-secret-key",
                "test-bucket",
                true,
                "http://localhost:3902/",
                new GarageProperties.Image(5, 10_000_000, List.of("image/jpeg", "image/png", "image/webp"))
        );
        imageService = new ImageServiceImpl(
                imageStorage,
                properties,
                imageRepository,
                userRepository
        );
    }

    @Test
    void garagePropertiesUseLocalDefaults() {
        GarageProperties properties = new GarageProperties(
                null,
                null,
                "test-access-key",
                "test-secret-key",
                null,
                null,
                null,
                null
        );

        assertThat(properties.endpoint()).isEqualTo("http://localhost:3900");
        assertThat(properties.region()).isEqualTo("garage");
        assertThat(properties.bucketName()).isEqualTo("commonplant-local");
        assertThat(properties.pathStyleAccessEnabled()).isTrue();
        assertThat(properties.publicBaseUrl())
                .isEqualTo("http://localhost:3902");
        assertThat(properties.image().maxUploadCount()).isEqualTo(5);
        assertThat(properties.image().maxSizeBytes()).isEqualTo(10_485_760);
        assertThat(properties.image().allowedContentTypes())
                .containsExactly("image/jpeg", "image/png", "image/webp");
    }

    @Test
    void uploadImageStoresObjectAndMetadata() {
        User user = createUser();
        MockMultipartFile imageFile = createImageFile("profile.png");
        when(userRepository.findByNanoIdAndStatus(NANO_ID, UserStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(imageRepository.save(any(Image.class))).thenAnswer(invocation -> invocation.getArgument(0));

        String imageKey = imageService.uploadImage(NANO_ID, ImagePath.user(NANO_ID), imageFile);

        assertThat(imageKey)
                .startsWith("images/users/" + NANO_ID + "/")
                .endsWith(".png");
        verify(imageStorage).upload(imageKey, "image/png", imageFile);
        verify(imageRepository).save(any(Image.class));
    }

    @Test
    void getImageUrlReturnsPublicUrl_orNullWithoutKey() {
        when(imageRepository.findByImageKey(EXISTING_IMAGE_KEY)).thenReturn(Optional.of(createImage(createUser())));
        when(imageStorage.getPublicUrl(EXISTING_IMAGE_KEY)).thenReturn("http://localhost:3902/" + EXISTING_IMAGE_KEY);

        assertThat(imageService.getImageUrl(EXISTING_IMAGE_KEY))
                .isEqualTo("http://localhost:3902/" + EXISTING_IMAGE_KEY);
        assertThat(imageService.getImageUrl(null)).isNull();
    }

    @Test
    void getImageUrlReturnsNull_whenImageRowIsMissing() {
        when(imageRepository.findByImageKey(EXISTING_IMAGE_KEY)).thenReturn(Optional.empty());

        assertThat(imageService.getImageUrl(EXISTING_IMAGE_KEY)).isNull();
        verifyNoInteractions(imageStorage);
    }

    @Test
    void deleteImageStillRemovesObject_whenImageRowIsMissing() {
        when(userRepository.findByNanoIdAndStatus(NANO_ID, UserStatus.ACTIVE)).thenReturn(Optional.of(createUser()));
        when(imageRepository.findByImageKey(EXISTING_IMAGE_KEY)).thenReturn(Optional.empty());

        imageService.deleteImage(NANO_ID, EXISTING_IMAGE_KEY);

        verify(imageStorage).delete(EXISTING_IMAGE_KEY);
    }

    @Test
    void replaceImageCreatesNewRow_whenImageRowIsMissing() {
        MockMultipartFile imageFile = createImageFile("profile.png");
        when(userRepository.findByNanoIdAndStatus(NANO_ID, UserStatus.ACTIVE)).thenReturn(Optional.of(createUser()));
        when(imageRepository.findByImageKey(EXISTING_IMAGE_KEY)).thenReturn(Optional.empty());

        String imageKey = imageService.replaceImage(NANO_ID, ImagePath.user(NANO_ID), EXISTING_IMAGE_KEY, imageFile);

        assertThat(imageKey).startsWith("images/users/" + NANO_ID + "/");
        verify(imageRepository).save(any(Image.class));
        verify(imageStorage).delete(EXISTING_IMAGE_KEY);
    }

    @Test
    void updateImageMovesLegacyObjectToPlantDirectory() {
        User user = createUser();
        Image image = createImage(user);
        MockMultipartFile imageFile = createImageFile("plant.png");
        when(userRepository.findByNanoIdAndStatus(NANO_ID, UserStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(imageRepository.findByImageKey(EXISTING_IMAGE_KEY)).thenReturn(Optional.of(image));

        String imageKey = imageService.updateImage(
                NANO_ID, ImagePath.plant("PLACE01", 42L), EXISTING_IMAGE_KEY, null, imageFile, INVALID_KEY);

        assertThat(imageKey)
                .startsWith("images/places/PLACE01/plants/42/")
                .endsWith(".png");
        verify(imageStorage).upload(imageKey, "image/png", imageFile);
    }

    @Test
    void deleteImageDefersObjectRemovalUntilCommit() {
        User user = createUser();
        Image image = createImage(user);
        when(userRepository.findByNanoIdAndStatus(NANO_ID, UserStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(imageRepository.findByImageKey(EXISTING_IMAGE_KEY)).thenReturn(Optional.of(image));
        TransactionSynchronizationManager.initSynchronization();

        try {
            imageService.deleteImage(NANO_ID, EXISTING_IMAGE_KEY);

            verify(imageRepository).delete(image);
            verify(imageStorage, never()).delete(any());

            List<TransactionSynchronization> synchronizations =
                    TransactionSynchronizationManager.getSynchronizations();
            synchronizations.forEach(TransactionSynchronization::afterCommit);
            synchronizations.forEach(synchronization ->
                    synchronization.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));

            verify(imageStorage).delete(EXISTING_IMAGE_KEY);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void uploadedObjectIsRemovedWhenTransactionRollsBack() {
        User user = createUser();
        MockMultipartFile imageFile = createImageFile("profile.png");
        when(userRepository.findByNanoIdAndStatus(NANO_ID, UserStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(imageRepository.save(any(Image.class))).thenAnswer(invocation -> invocation.getArgument(0));
        TransactionSynchronizationManager.initSynchronization();

        try {
            String imageKey = imageService.uploadImage(NANO_ID, ImagePath.user(NANO_ID), imageFile);

            verify(imageStorage, never()).delete(any());
            TransactionSynchronizationManager.getSynchronizations().forEach(synchronization ->
                    synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

            verify(imageStorage).delete(imageKey);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void updateImageKeepsImage_whenSameKeyIsRequested() {
        assertThat(update(EXISTING_IMAGE_KEY, EXISTING_IMAGE_KEY)).isEqualTo(EXISTING_IMAGE_KEY);

        verifyNoInteractions(imageRepository, imageStorage);
    }

    @Test
    void updateImageDeletesImage_whenKeyIsNotRequested() {
        User user = createUser();
        Image image = createImage(user);
        when(userRepository.findByNanoIdAndStatus(NANO_ID, UserStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(imageRepository.findByImageKey(EXISTING_IMAGE_KEY)).thenReturn(Optional.of(image));

        assertThat(update(EXISTING_IMAGE_KEY, null)).isNull();
        verify(imageRepository).delete(image);
    }

    @Test
    void updateImageRejectsDifferentKey_withCallerErrorCode() {
        assertThatThrownBy(() -> update(EXISTING_IMAGE_KEY, "images/other.png"))
                .isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(INVALID_KEY);
        assertThatThrownBy(() -> update(null, "images/other.png"))
                .isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(INVALID_KEY);
    }

    @Test
    void doesNothing_whenThereIsNoFileOrKey() {
        MockMultipartFile empty = new MockMultipartFile("image", new byte[0]);
        ImagePath path = ImagePath.user(NANO_ID);

        assertThat(imageService.uploadImage(NANO_ID, path, null)).isNull();
        assertThat(imageService.uploadImage(NANO_ID, path, empty)).isNull();
        assertThat(imageService.replaceImage(NANO_ID, path, EXISTING_IMAGE_KEY, null)).isEqualTo(EXISTING_IMAGE_KEY);
        imageService.deleteImage(NANO_ID, null);

        verifyNoInteractions(imageRepository, imageStorage);
    }

    @Test
    void uploadImageRejectsUnsupportedType() {
        when(userRepository.findByNanoIdAndStatus(NANO_ID, UserStatus.ACTIVE)).thenReturn(Optional.of(createUser()));
        MockMultipartFile gif = new MockMultipartFile("image", "a.gif", "image/gif", new byte[]{1});

        assertThatThrownBy(() -> imageService.uploadImage(NANO_ID, ImagePath.user(NANO_ID), gif))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ImageErrorCode.INVALID_IMAGE_CONTENT_TYPE);
        verifyNoInteractions(imageStorage);
    }

    private String update(String existingKey, String requestedKey) {
        return imageService.updateImage(
                NANO_ID, ImagePath.plant("PLACE01", 42L), existingKey, requestedKey, null, INVALID_KEY);
    }

    private MockMultipartFile createImageFile(String fileName) {
        return new MockMultipartFile("image", fileName, "image/png", new byte[]{1, 2, 3});
    }

    private Image createImage(User user) {
        return Image.builder()
                .user(user)
                .imageKey(EXISTING_IMAGE_KEY)
                .contentType("image/png")
                .sizeBytes(1024L)
                .build();
    }

    private User createUser() {
        return User.builder()
                .nanoId(NANO_ID)
                .name("tester")
                .email("tester@example.com")
                .provider(Provider.GOOGLE)
                .providerId("provider-id")
                .build();
    }
}
