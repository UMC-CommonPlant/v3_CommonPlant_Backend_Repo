package com.commonplant.garden.user.service;

import com.commonplant.garden.belong.entity.BelongRepository;
import com.commonplant.garden.common.exception.BusinessException;
import com.commonplant.garden.image.service.ImageService;
import com.commonplant.garden.image.service.ImagePath;
import com.commonplant.garden.user.dto.UserResponse;
import com.commonplant.garden.user.entity.User;
import com.commonplant.garden.user.entity.UserRepository;
import com.commonplant.garden.user.enums.Provider;
import com.commonplant.garden.user.enums.UserStatus;
import com.commonplant.garden.user.exception.UserErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    private static final String NANO_ID = "user-nano-id";

    @Mock
    private UserRepository userRepository;

    @Mock
    private BelongRepository belongRepository;

    @Mock
    private ImageService imageService;

    @InjectMocks
    private UserServiceImpl userService;

    @Test
    void getUserByNanoId_returnsActiveUser() {
        User user = createUser("홍길동");
        given(userRepository.findByNanoIdAndStatus(NANO_ID, UserStatus.ACTIVE))
                .willReturn(Optional.of(user));

        UserResponse response = userService.getUserByNanoId(NANO_ID);

        assertThat(response.getId()).isEqualTo(NANO_ID);
        assertThat(response.getName()).isEqualTo("홍길동");
        assertThat(response.getImgUrl()).isNull();
    }

    @Test
    void getUserByNanoId_throwsUserNotFound_whenActiveUserDoesNotExist() {
        given(userRepository.findByNanoIdAndStatus(NANO_ID, UserStatus.ACTIVE))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserByNanoId(NANO_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(UserErrorCode.USER_NOT_FOUND);
    }

    @Test
    void searchUserByName_returnsOnlyRepositoryResults() {
        User first = createUser("홍길동");
        User second = createUser("홍길순");
        given(userRepository.findTop50ByNameContainingAndStatusOrderByNameAscUserIdxAsc("홍길", UserStatus.ACTIVE))
                .willReturn(List.of(first, second));

        List<UserResponse.SearchResponse> responses = userService.searchUserByName("홍길");

        assertThat(responses)
                .extracting(UserResponse.SearchResponse::getName)
                .containsExactly("홍길동", "홍길순");
    }

    @Test
    void searchUserByName_throwsInvalidSearchKeyword_whenKeywordIsBlank() {
        assertThatThrownBy(() -> userService.searchUserByName(" "))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(UserErrorCode.INVALID_SEARCH_KEYWORD);

        verifyNoInteractions(userRepository, imageService);
    }

    @Test
    void updateUser_keepsProfile_whenRequestAndImageAreAbsent() {
        User user = createUser("홍길동");
        given(userRepository.findByNanoIdAndStatus(NANO_ID, UserStatus.ACTIVE))
                .willReturn(Optional.of(user));

        UserResponse response = userService.updateUser(NANO_ID, null, null);

        assertThat(response.getName()).isEqualTo("홍길동");
        assertThat(response.getImgUrl()).isNull();
    }

    @Test
    void updateUser_savesImageUnderUserPath() {
        User user = createUser("홍길동");
        MockMultipartFile image = new MockMultipartFile("image", "a.png", "image/png", new byte[]{1});
        given(userRepository.findByNanoIdAndStatus(NANO_ID, UserStatus.ACTIVE))
                .willReturn(Optional.of(user));
        given(imageService.replaceImage(NANO_ID, ImagePath.user(NANO_ID), null, image)).willReturn("new-key");

        userService.updateUser(NANO_ID, null, image);

        assertThat(user.getImgUrl()).isEqualTo("new-key");
    }

    @Test
    void deleteUser_hardDeletesUser_whenNoPlaceRemains() {
        User user = createUser("홍길동");
        given(userRepository.findByNanoIdAndStatus(NANO_ID, UserStatus.ACTIVE))
                .willReturn(Optional.of(user));
        given(belongRepository.getPlaceIdsByUser(NANO_ID)).willReturn(List.of());

        userService.deleteUser(NANO_ID);

        verify(userRepository).delete(user);
    }

    @Test
    void deleteUser_deletesProfileImage_beforeDeletingUser() {
        User user = createUser("홍길동");
        user.updateImageKey("users/user-nano-id/profile.png");
        given(userRepository.findByNanoIdAndStatus(NANO_ID, UserStatus.ACTIVE))
                .willReturn(Optional.of(user));
        given(belongRepository.getPlaceIdsByUser(NANO_ID)).willReturn(List.of());

        userService.deleteUser(NANO_ID);

        InOrder inOrder = inOrder(imageService, userRepository);
        inOrder.verify(imageService).deleteImage(NANO_ID, "users/user-nano-id/profile.png");
        inOrder.verify(userRepository).delete(user);
    }

    @Test
    void deleteUser_throwsPlaceRemaining_whenUserStillBelongsToPlace() {
        User user = createUser("홍길동");
        given(userRepository.findByNanoIdAndStatus(NANO_ID, UserStatus.ACTIVE))
                .willReturn(Optional.of(user));
        given(belongRepository.getPlaceIdsByUser(NANO_ID)).willReturn(List.of(1L));

        assertThatThrownBy(() -> userService.deleteUser(NANO_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(UserErrorCode.USER_PLACE_REMAINING);
        verify(userRepository, never()).delete(user);
        verifyNoInteractions(imageService);
    }

    private User createUser(String name) {
        return User.builder()
                .nanoId(NANO_ID)
                .name(name)
                .email(name + "@example.com")
                .introduction("식물을 키우고 있습니다.")
                .provider(Provider.GOOGLE)
                .providerId("provider-id")
                .build();
    }
}
