package com.commonplant.garden.auth.service.social;

import com.commonplant.garden.auth.exception.AuthErrorCode;
import com.commonplant.garden.common.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * Kakao accessToken 검증
 * Flutter kakao_flutter_sdk → accessToken 전달
 * → 토큰 정보 API 로 우리 앱(app_id)에 발급된 토큰인지 확인
 * → Kakao 사용자 정보 API 호출로 사용자 정보 조회
 */
@Slf4j
@Component
public class KakaoTokenVerifier {

    private final RestClient restClient;
    private final String userInfoUrl;
    private final String tokenInfoUrl;
    private final String appId;

    public KakaoTokenVerifier(
            RestClient restClient,
            @Value("${social.kakao.user-info-url}") String userInfoUrl,
            @Value("${social.kakao.token-info-url}") String tokenInfoUrl,
            @Value("${social.kakao.app-id:}") String appId
    ) {
        this.restClient = restClient;
        this.userInfoUrl = userInfoUrl;
        this.tokenInfoUrl = tokenInfoUrl;
        this.appId = appId;
        if (!StringUtils.hasText(appId)) {
            log.warn("KAKAO_APP_ID is not configured. Kakao access token app_id is NOT verified.");
        }
    }

    @SuppressWarnings("unchecked")
    public SocialUserInfo verify(String accessToken) {
        verifyAppId(accessToken);

        Map<String, Object> response = get(userInfoUrl, accessToken);

        String providerId = String.valueOf(response.get("id"));

        Map<String, Object> kakaoAccount = (Map<String, Object>) response.get("kakao_account");
        if (kakaoAccount == null) {
            throw new BusinessException(AuthErrorCode.INVALID_SOCIAL_TOKEN);
        }

        String email = (String) kakaoAccount.get("email");
        if (email == null || email.isBlank()) {
            throw new BusinessException(AuthErrorCode.KAKAO_EMAIL_REQUIRED);
        }

        Map<String, Object> profile = (Map<String, Object>) kakaoAccount.get("profile");
        String name = profile != null ? (String) profile.getOrDefault("nickname", "") : "";
        String profileImageUrl = profile != null ? (String) profile.getOrDefault("profile_image_url", null) : null;

        return SocialUserInfo.builder()
                .providerId(providerId)
                .email(email)
                .name(name)
                .profileImageUrl(profileImageUrl)
                .build();
    }

    /** 다른 카카오 앱이 발급받은 토큰으로 로그인하는 것을 차단한다. */
    private void verifyAppId(String accessToken) {
        if (!StringUtils.hasText(appId)) {
            return;
        }
        Object tokenAppId = get(tokenInfoUrl, accessToken).get("app_id");
        if (!appId.trim().equals(String.valueOf(tokenAppId))) {
            log.warn("Kakao access token issued for another app: app_id={}", tokenAppId);
            throw new BusinessException(AuthErrorCode.INVALID_SOCIAL_TOKEN);
        }
    }

    private Map<String, Object> get(String url, String accessToken) {
        Map<String, Object> response;
        try {
            response = restClient.get()
                    .uri(url)
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
        } catch (HttpClientErrorException e) {
            log.warn("Kakao 4xx: url={}, body={}", url, e.getResponseBodyAsString());
            throw new BusinessException(AuthErrorCode.INVALID_SOCIAL_TOKEN);
        } catch (Exception e) {
            log.error("Kakao token verification failed: url={}", url, e);
            throw new BusinessException(AuthErrorCode.INVALID_SOCIAL_TOKEN);
        }
        if (response == null) {
            throw new BusinessException(AuthErrorCode.INVALID_SOCIAL_TOKEN);
        }
        return response;
    }
}
