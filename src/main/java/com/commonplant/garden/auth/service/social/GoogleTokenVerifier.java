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

import java.util.List;
import java.util.Map;

/**
 * Google idToken 검증
 * Flutter google_sign_in SDK → idToken 전달
 * → Google tokeninfo API 호출로 검증
 * → aud 가 우리 앱의 클라이언트 ID 인지 확인 (다른 앱이 발급받은 토큰으로 로그인하는 것을 차단)
 */
@Slf4j
@Component
public class GoogleTokenVerifier {

    private final RestClient restClient;
    private final String tokenInfoUrl;
    private final List<String> clientIds;

    public GoogleTokenVerifier(
            RestClient restClient,
            @Value("${social.google.token-info-url}") String tokenInfoUrl,
            @Value("${social.google.client-ids:}") List<String> clientIds
    ) {
        this.restClient = restClient;
        this.tokenInfoUrl = tokenInfoUrl;
        this.clientIds = clientIds;
        if (clientIds.isEmpty()) {
            log.warn("GOOGLE_CLIENT_IDS is not configured. Google idToken audience is NOT verified.");
        }
    }

    public SocialUserInfo verify(String idToken) {
        Map<String, Object> claims;
        try {
            claims = restClient.get()
                    .uri(tokenInfoUrl + "?id_token={idToken}", idToken)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
        } catch (HttpClientErrorException e) {
            log.warn("Google tokeninfo 4xx: {}", e.getResponseBodyAsString());
            throw new BusinessException(AuthErrorCode.INVALID_SOCIAL_TOKEN);
        } catch (Exception e) {
            log.error("Google token verification failed", e);
            throw new BusinessException(AuthErrorCode.INVALID_SOCIAL_TOKEN);
        }

        if (claims == null || claims.containsKey("error")) {
            throw new BusinessException(AuthErrorCode.INVALID_SOCIAL_TOKEN);
        }

        if (!clientIds.isEmpty() && !clientIds.contains(String.valueOf(claims.get("aud")))) {
            log.warn("Google idToken issued for another client: aud={}", claims.get("aud"));
            throw new BusinessException(AuthErrorCode.INVALID_SOCIAL_TOKEN);
        }

        // 이메일 scope 없이 발급된 토큰은 회원 식별에 쓸 수 없다
        if (!StringUtils.hasText((String) claims.get("email"))) {
            throw new BusinessException(AuthErrorCode.INVALID_SOCIAL_TOKEN);
        }

        long exp = Long.parseLong(claims.get("exp").toString());
        if (exp < System.currentTimeMillis() / 1000) {
            throw new BusinessException(AuthErrorCode.EXPIRED_SOCIAL_TOKEN);
        }

        return SocialUserInfo.builder()
                .providerId((String) claims.get("sub"))
                .email((String) claims.get("email"))
                .name((String) claims.getOrDefault("name", ""))
                .profileImageUrl((String) claims.getOrDefault("picture", null))
                .build();
    }
}
