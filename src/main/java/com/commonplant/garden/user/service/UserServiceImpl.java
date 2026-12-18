package com.commonplant.garden.user.service;

import com.commonplant.garden.belong.entity.BelongRepository;
import com.commonplant.garden.common.exception.BusinessException;
import com.commonplant.garden.image.service.ImageService;
import com.commonplant.garden.image.service.ImagePath;
import com.commonplant.garden.user.dto.UserRequest;
import com.commonplant.garden.user.dto.UserResponse;
import com.commonplant.garden.user.entity.User;
import com.commonplant.garden.user.entity.UserRepository;
import com.commonplant.garden.user.enums.UserStatus;
import com.commonplant.garden.user.exception.UserErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final BelongRepository belongRepository;
    private final S3Service s3Service;

    @Override
    public UserResponse getUserByNanoId(String nanoId) {
        User user = findActiveUserByNanoId(nanoId);
        return UserResponse.from(user, imageService.getImageUrl(user.getImgUrl()));
    }

    @Override
    public List<UserResponse.SearchResponse> searchUserByName(String keyword){
        validateSearchKeyword(keyword);

        List<User> users = userRepository
                .findTop50ByNameContainingAndStatusOrderByNameAscUserIdxAsc(keyword, UserStatus.ACTIVE);
        if (users.isEmpty()) {
            throw new BusinessException(UserErrorCode.USER_NOT_FOUND);
        }

        return users.stream()
                .map(user -> UserResponse.SearchResponse.from(user, resolveImageUrl(user.getImgUrl())))
                .toList();
    }

    @Override
    @Transactional
    public UserResponse updateUser(String nanoId, UserRequest.UpdateRequest request, MultipartFile image) {
        User user = findActiveUserByNanoId(nanoId);

        user.updateProfile(
                request == null ? null : request.getName(),
                request == null ? null : request.getIntroduction()
        );

        // 이미지 파일이 함께 오면 교체하고, 없으면 기존 이미지를 그대로 둔다.
        user.updateImageKey(imageService.replaceImage(nanoId, ImagePath.user(nanoId), user.getImgUrl(), image));

        return UserResponse.from(user, imageService.getImageUrl(user.getImgUrl()));
    }

    /**
     * 회원 탈퇴: 사용자 개인정보를 즉시 파기한다(users 행 삭제).
     * - Place.owner / Belong.user 는 ON DELETE CASCADE 라서, 참여 중인 장소가 남아 있으면
     *   공유 장소 전체가 함께 지워진다. Place 탈퇴 처리가 먼저 끝났는지 확인한다.
     * - 프로필 이미지는 Image 행과 저장소 객체를 함께 지운다(객체는 커밋 이후 삭제).
     */
    @Override
    @Transactional
    public void deleteUser(String nanoId) {
        User user = findActiveUserByNanoId(nanoId);

        if (!belongRepository.getPlaceIdsByUser(nanoId).isEmpty()) {
            throw new BusinessException(UserErrorCode.USER_PLACE_REMAINING);
        }

        if (StringUtils.hasText(user.getImgUrl())) {
            s3Service.deleteImage(nanoId, user.getImgUrl());
        }

        userRepository.delete(user);
    }

    // ── helper ──────────────────────────────────────────────────────────────
    /** Active 사용자 조회 로직 - nanoId. Place, Friend 에서도 사용한다. */
    public User findActiveUserByNanoId(String nanoId) {
        return userRepository.findByNanoIdAndStatus(nanoId, UserStatus.ACTIVE)
                .orElseThrow(() -> new BusinessException(UserErrorCode.USER_NOT_FOUND));
    }

    private void validateSearchKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            throw new BusinessException(UserErrorCode.INVALID_SEARCH_KEYWORD);
        }
    }

    /** Active 사용자 조회 로직 - username */
    public List<UserResponse> searchActiveUsersByUsername(String keyword) {
        validateSearchKeyword(keyword);

        List<User> users = userRepository.findByNameContainingAndStatus(keyword, UserStatus.ACTIVE);

        if (users.isEmpty()) {
            throw new BusinessException(UserErrorCode.USER_NOT_FOUND);
        }

        return users.stream()
                .map(user -> UserResponse.from(user, imageService.getImageUrl(user.getImgUrl())))
                .collect(Collectors.toList());
    }

    // ── S3 helper ──────────────────────────────────────────────────────
    private boolean hasFile(MultipartFile image) {
        return image != null && !image.isEmpty();
    }

    /** 기존 이미지가 있으면 교체하고, 없으면 새로 업로드한 뒤 key 를 반환한다. */
    private String uploadOrReplaceImage(String nanoId, String existingImageKey, MultipartFile image) {
        if (StringUtils.hasText(existingImageKey)) {
            return s3Service.updateImage(nanoId, existingImageKey, image).getKey();
        }
        return s3Service.uploadImage(nanoId, image).getKey();
    }

    private String resolveImageUrl(String imageKey) {
        if (!StringUtils.hasText(imageKey)) {
            return null;
        }
        return s3Service.getImageUrl(imageKey);
    }
}
