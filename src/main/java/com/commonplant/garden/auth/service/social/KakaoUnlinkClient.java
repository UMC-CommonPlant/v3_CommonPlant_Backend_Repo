package com.commonplant.garden.auth.service.social;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

/**
 * Kakao 연결 끊기 (회원 탈퇴 시 호출)
 * 서버는 사용자의 카카오 access token 을 보관하지 않으므로 Admin Key + 회원번호(providerId) 방식을 사용한다.
 * https://developers.kakao.com/docs/latest/ko/kakaologin/rest-api#unlink
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KakaoUnlinkClient {

    @Value("${social.kakao.unlink-url}")
    private String unlinkUrl;

    @Value("${social.kakao.admin-key:}")
    private String adminKey;

    private final RestClient restClient;

    /**
     * @return 연결 끊기 요청이 성공했으면 true
     */
    public boolean unlink(String providerId) {
        if (!StringUtils.hasText(adminKey)) {
            log.warn("Kakao admin key is not configured. skip unlink: providerId={}", providerId);
            return false;
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("target_id_type", "user_id");
        form.add("target_id", providerId);

        restClient.post()
                .uri(unlinkUrl)
                .header("Authorization", "KakaoAK " + adminKey)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .toBodilessEntity();
        return true;
    }
}
