package com.commonplant.garden.auth.service.social;

import com.commonplant.garden.user.enums.Provider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class SocialUnlinkServiceTest {

    @Mock
    private KakaoUnlinkClient kakaoUnlinkClient;

    @InjectMocks
    private SocialUnlinkService socialUnlinkService;

    @Test
    void unlink_callsKakaoClient_forKakaoUser() {
        socialUnlinkService.unlink(Provider.KAKAO, "kakao-123");

        verify(kakaoUnlinkClient).unlink("kakao-123");
    }

    @Test
    void unlink_doesNotCallServer_forGoogleUser() {
        socialUnlinkService.unlink(Provider.GOOGLE, "google-sub");

        verifyNoInteractions(kakaoUnlinkClient);
    }

    @Test
    void unlink_swallowsFailure_soWithdrawalContinues() {
        given(kakaoUnlinkClient.unlink("kakao-123")).willThrow(new IllegalStateException("kakao down"));

        assertThatCode(() -> socialUnlinkService.unlink(Provider.KAKAO, "kakao-123"))
                .doesNotThrowAnyException();
    }
}
