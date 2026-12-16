package com.commonplant.garden.user.facade;

import com.commonplant.garden.auth.service.social.SocialUnlinkService;
import com.commonplant.garden.common.exception.BusinessException;
import com.commonplant.garden.memo.service.MemoCleaner;
import com.commonplant.garden.place.service.PlaceService;
import com.commonplant.garden.user.entity.User;
import com.commonplant.garden.user.enums.Provider;
import com.commonplant.garden.user.exception.UserErrorCode;
import com.commonplant.garden.user.service.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class UserWithdrawalFacadeTest {

    private static final String NANO_ID = "user-nano-id";

    @Mock private UserServiceImpl userService;
    @Mock private PlaceService placeService;
    @Mock private MemoCleaner memoCleaner;
    @Mock private SocialUnlinkService socialUnlinkService;
    @Mock private PlatformTransactionManager transactionManager;

    private UserWithdrawalFacade facade;

    @BeforeEach
    void setUp() {
        facade = new UserWithdrawalFacade(userService, placeService, memoCleaner, socialUnlinkService,
                new TransactionTemplate(transactionManager));
    }

    @Test
    void withdraw_leavesPlaces_deletesUser_thenUnlinksSocialAfterCommit() {
        given(userService.findActiveUserByNanoId(NANO_ID)).willReturn(createUser());

        facade.withdraw(NANO_ID);

        InOrder inOrder = inOrder(placeService, memoCleaner, userService, transactionManager, socialUnlinkService);
        inOrder.verify(placeService).leaveAllPlace(NANO_ID);
        inOrder.verify(memoCleaner).deleteAllByWriter(NANO_ID);
        inOrder.verify(userService).deleteUser(NANO_ID);
        inOrder.verify(transactionManager).commit(any());
        inOrder.verify(socialUnlinkService).unlink(Provider.KAKAO, "kakao-123");
    }

    @Test
    void withdraw_doesNotUnlinkSocial_whenUserDeletionFails() {
        given(userService.findActiveUserByNanoId(NANO_ID)).willReturn(createUser());
        willThrow(new BusinessException(UserErrorCode.USER_PLACE_REMAINING)).given(userService).deleteUser(NANO_ID);

        assertThatThrownBy(() -> facade.withdraw(NANO_ID)).isInstanceOf(BusinessException.class);

        verify(transactionManager).rollback(any());
        verifyNoInteractions(socialUnlinkService);
    }

    @Test
    void withdraw_doesNotUnlinkSocial_whenCommitFails() {
        given(userService.findActiveUserByNanoId(NANO_ID)).willReturn(createUser());
        willThrow(new DataIntegrityViolationException("fk")).given(transactionManager).commit(any());

        assertThatThrownBy(() -> facade.withdraw(NANO_ID)).isInstanceOf(DataIntegrityViolationException.class);

        verifyNoInteractions(socialUnlinkService);
    }

    @Test
    void withdraw_throwsUserNotFound_beforeTouchingOtherDomains() {
        given(userService.findActiveUserByNanoId(NANO_ID))
                .willThrow(new BusinessException(UserErrorCode.USER_NOT_FOUND));

        assertThatThrownBy(() -> facade.withdraw(NANO_ID)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(placeService, memoCleaner, socialUnlinkService);
    }

    private User createUser() {
        return User.builder()
                .nanoId(NANO_ID)
                .name("홍길동")
                .email("hong@example.com")
                .provider(Provider.KAKAO)
                .providerId("kakao-123")
                .build();
    }
}
