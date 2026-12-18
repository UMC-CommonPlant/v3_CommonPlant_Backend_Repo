package com.commonplant.garden.image.service;

import com.commonplant.garden.common.config.GarageProperties;
import com.commonplant.garden.common.exception.BusinessException;
import com.commonplant.garden.common.exception.ErrorCode;
import com.commonplant.garden.common.util.IdUtil;
import com.commonplant.garden.image.exception.ImageErrorCode;
import com.commonplant.garden.image.storage.ImageStorage;
import com.commonplant.garden.s3.entity.Image;
import com.commonplant.garden.s3.entity.ImageRepository;
import com.commonplant.garden.user.entity.User;
import com.commonplant.garden.user.entity.UserRepository;
import com.commonplant.garden.user.enums.UserStatus;
import com.commonplant.garden.user.exception.UserErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;
import java.util.Optional;

/**
 * 이미지 규칙과 images 테이블을 담당한다. 실제 파일 저장은 {@link ImageStorage} 에 맡긴다.
 *
 * 파일 저장소는 DB 트랜잭션에 포함되지 않으므로 순서로 정합성을 맞춘다.
 * - 새 파일: 먼저 업로드하고, 트랜잭션이 롤백되면 삭제한다.
 * - 기존 파일: 커밋된 뒤에 삭제한다. 롤백되었을 때 DB 가 가리키는 파일이 사라지지 않게 하기 위함이다.
 *
 * 이미지 소유자는 확인하지 않는다. 장소 멤버가 서로의 식물 사진을 바꿀 수 있어야 하므로 권한은 호출하는 도메인에서 확인한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ImageServiceImpl implements ImageService {

    private static final int MAX_EXTENSION_LENGTH = 10;

    private final ImageStorage imageStorage;
    private final GarageProperties garageProperties;
    private final ImageRepository imageRepository;
    private final UserRepository userRepository;

    // ── public ──────────────────────────────────────────────────────

    @Override
    public String getImageUrl(String imageKey) {
        if (!StringUtils.hasText(imageKey)) {
            return null;
        }
        // 이미지 한 건 때문에 목록 전체가 실패하지 않도록 예외를 던지지 않는다.
        if (imageRepository.findByImageKey(imageKey).isEmpty()) {
            log.warn("Image row not found: key={}", imageKey);
            return null;
        }
        return imageStorage.getPublicUrl(imageKey);
    }

    @Override
    @Transactional
    public String uploadImage(String nanoId, ImagePath imagePath, MultipartFile image) {
        return hasFile(image) ? saveNewImage(nanoId, imagePath, image) : null;
    }

    @Override
    @Transactional
    public String replaceImage(String nanoId, ImagePath imagePath, String existingImageKey, MultipartFile image) {
        if (!hasFile(image)) {
            return existingImageKey;
        }
        return StringUtils.hasText(existingImageKey)
                ? overwriteImage(nanoId, imagePath, existingImageKey, image)
                : saveNewImage(nanoId, imagePath, image);
    }

    @Override
    @Transactional
    public String updateImage(
            String nanoId,
            ImagePath imagePath,
            String existingImageKey,
            String requestedImageKey,
            MultipartFile image,
            ErrorCode invalidKeyError
    ) {
        if (hasFile(image)) {
            return replaceImage(nanoId, imagePath, existingImageKey, image);
        }

        if (StringUtils.hasText(requestedImageKey)) {
            if (!requestedImageKey.trim().equals(existingImageKey)) {
                throw new BusinessException(invalidKeyError);
            }
            return existingImageKey;
        }

        deleteImage(nanoId, existingImageKey);
        return null;
    }

    @Override
    @Transactional
    public void deleteImage(String nanoId, String imageKey) {
        if (!StringUtils.hasText(imageKey)) {
            return;
        }
        findActiveUser(nanoId);
        // 이미지 행이 이미 없더라도 탈퇴와 삭제가 막히지 않도록 남은 파일만 정리한다.
        imageRepository.findByImageKey(imageKey).ifPresentOrElse(
                imageRepository::delete,
                () -> log.warn("Image row not found on delete: key={}", imageKey));
        deleteObjectAfterCommit(imageKey);
    }

    // ── private: 이미지 저장·교체 ──────────────────────────────────────

    private String saveNewImage(String nanoId, ImagePath imagePath, MultipartFile imageFile) {
        User user = findActiveUser(nanoId);
        String imageKey = putNewObject(imagePath, imageFile);

        imageRepository.save(Image.builder()
                .user(user)
                .imageKey(imageKey)
                .contentType(normalizeContentType(imageFile.getContentType()))
                .sizeBytes(imageFile.getSize())
                .build());
        return imageKey;
    }

    /** Image 행은 유지하고 새 파일의 key 로 바꾼다. 공개 URL 이 오래 캐시되므로 같은 key 에 덮어쓰지 않는다. */
    private String overwriteImage(String nanoId, ImagePath imagePath, String existingImageKey, MultipartFile imageFile) {
        findActiveUser(nanoId);
        Optional<Image> existingImage = imageRepository.findByImageKey(existingImageKey);
        if (existingImage.isEmpty()) {
            log.warn("Image row not found on replace: key={}", existingImageKey);
            String imageKey = saveNewImage(nanoId, imagePath, imageFile);
            deleteObjectAfterCommit(existingImageKey);
            return imageKey;
        }

        String imageKey = putNewObject(imagePath, imageFile);
        existingImage.get().update(imageKey, normalizeContentType(imageFile.getContentType()), imageFile.getSize());
        deleteObjectAfterCommit(existingImageKey);
        return imageKey;
    }

    /** 검증 후 새 key 로 업로드하고, 롤백되면 지우도록 예약한다. */
    private String putNewObject(ImagePath imagePath, MultipartFile imageFile) {
        validateImageFile(imageFile);

        String imageKey = createImageKey(imagePath, imageFile.getOriginalFilename());
        imageStorage.upload(imageKey, normalizeContentType(imageFile.getContentType()), imageFile);
        deleteObjectOnRollback(imageKey);
        return imageKey;
    }

    // ── private: 조회·검증 ────────────────────────────────────────────

    private boolean hasFile(MultipartFile image) {
        return image != null && !image.isEmpty();
    }

    private User findActiveUser(String nanoId) {
        return userRepository.findByNanoIdAndStatus(nanoId, UserStatus.ACTIVE)
                .orElseThrow(() -> new BusinessException(UserErrorCode.USER_NOT_FOUND));
    }

    private void validateImageFile(MultipartFile imageFile) {
        validateImageContentType(imageFile.getContentType());
        if (imageFile.getSize() > garageProperties.image().maxSizeBytes()) {
            throw new BusinessException(ImageErrorCode.INVALID_IMAGE_SIZE);
        }
    }

    private void validateImageContentType(String contentType) {
        String normalizedContentType = normalizeContentType(contentType);
        if (!garageProperties.image().allowedContentTypes().contains(normalizedContentType)) {
            throw new BusinessException(ImageErrorCode.INVALID_IMAGE_CONTENT_TYPE);
        }
    }

    // ── private: 커밋·롤백 후 파일 정리 ─────────────────────────────────

    /** 트랜잭션 밖에서 호출되면 바로 삭제한다. */
    private void deleteObjectAfterCommit(String imageKey) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            imageStorage.delete(imageKey);
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteObjectQuietly(imageKey, "committed object replacement");
            }
        });
    }

    /** 트랜잭션이 없으면 롤백도 없으므로 예약하지 않는다. */
    private void deleteObjectOnRollback(String imageKey) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    deleteObjectQuietly(imageKey, "rolled-back object upload");
                }
            }
        });
    }

    /** DB 처리가 이미 끝난 뒤라 실패해도 예외를 던지지 않고 로그만 남긴다. */
    private void deleteObjectQuietly(String imageKey, String operation) {
        try {
            imageStorage.delete(imageKey);
        } catch (BusinessException e) {
            log.error("Failed to clean up image after {}: key={}", operation, imageKey, e);
        }
    }

    // ── private: key 생성 ─────────────────────────────────────────────

    /** 원본 파일명은 확장자만 사용한다. */
    private String createImageKey(ImagePath imagePath, String fileName) {
        return imagePath.directory() + "/" + IdUtil.generateUuid() + extractExtension(fileName);
    }

    /** 영문 소문자와 숫자만 남긴 확장자(점 포함). 없거나 너무 길면 빈 문자열 */
    private String extractExtension(String fileName) {
        if (!StringUtils.hasText(fileName)) {
            return "";
        }

        String trimmedFileName = fileName.trim();
        int dotIndex = trimmedFileName.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == trimmedFileName.length() - 1) {
            return "";
        }

        String extension = trimmedFileName.substring(dotIndex + 1)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]", "");
        if (!StringUtils.hasText(extension) || extension.length() > MAX_EXTENSION_LENGTH) {
            return "";
        }
        return "." + extension;
    }

    private String normalizeContentType(String contentType) {
        return contentType == null ? "" : contentType.toLowerCase(Locale.ROOT).trim();
    }
}
