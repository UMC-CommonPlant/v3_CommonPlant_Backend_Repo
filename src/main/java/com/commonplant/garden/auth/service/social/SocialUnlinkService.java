package com.commonplant.garden.auth.service.social;

import com.commonplant.garden.user.enums.Provider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 회원 탈퇴 시 소셜 제공자와의 연결을 끊는다.
 *
 * - KAKAO : 서버에서 Admin Key 로 연결 끊기 API 호출
 * - GOOGLE: 서버는 idToken 만 받으므로 revoke 할 토큰이 없다 → 앱에서 GoogleSignIn.disconnect() 호출
 * - APPLE : 아직 로그인 미지원 (AuthServiceImpl 에서 UNSUPPORTED_PROVIDER)
 *
 * 연결 끊기 실패가 개인정보 파기를 막지 않도록 예외를 삼키고 경고 로그만 남긴다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SocialUnlinkService {

    private final KakaoUnlinkClient kakaoUnlinkClient;

    public void unlink(Provider provider, String providerId) {
        if (provider == null) {
            return;
        }
        try {
            switch (provider) {
                case KAKAO -> kakaoUnlinkClient.unlink(providerId);
                case GOOGLE, APPLE -> log.info("{} unlink is handled by client app: providerId={}", provider, providerId);
            }
        } catch (Exception e) {
            log.warn("{} unlink failed: providerId={}", provider, providerId, e);
        }
    }
}
