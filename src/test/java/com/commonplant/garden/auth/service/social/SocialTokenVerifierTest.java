package com.commonplant.garden.auth.service.social;

import com.commonplant.garden.auth.exception.AuthErrorCode;
import com.commonplant.garden.common.exception.BusinessException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class SocialTokenVerifierTest {

    private static final String GOOGLE_URL = "https://google.test/tokeninfo";
    private static final String KAKAO_USER_URL = "https://kakao.test/me";
    private static final String KAKAO_TOKEN_URL = "https://kakao.test/token";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

    @Test
    void google_acceptsTokenIssuedForOurClient() {
        respond(GOOGLE_URL + "?id_token=token", googleClaims("our-ios", "\"email\":\"a@b.c\","));

        assertThat(google("our-web", "our-ios").verify("token").getProviderId()).isEqualTo("google-sub");
    }

    @Test
    void google_rejectsTokenIssuedForAnotherClient() {
        respond(GOOGLE_URL + "?id_token=token", googleClaims("evil-app", "\"email\":\"a@b.c\","));

        assertInvalid(() -> google("our-web").verify("token"));
    }

    @Test
    void google_skipsAudienceCheck_whenClientIdsAreNotConfigured() {
        respond(GOOGLE_URL + "?id_token=token", googleClaims("any", "\"email\":\"a@b.c\","));

        assertThat(google().verify("token").getEmail()).isEqualTo("a@b.c");
    }

    @Test
    void google_rejectsTokenWithoutEmail() {
        respond(GOOGLE_URL + "?id_token=token", googleClaims("our-web", ""));

        assertInvalid(() -> google("our-web").verify("token"));
    }

    @Test
    void google_encodesToken_soThatItCannotAddQueryParameters() {
        respond(GOOGLE_URL + "?id_token=x%26access_token%3Dy", googleClaims("our-web", "\"email\":\"a@b.c\","));

        google("our-web").verify("x&access_token=y");
        server.verify();
    }

    @Test
    void kakao_acceptsTokenIssuedForOurApp() {
        respond(KAKAO_TOKEN_URL, "{\"id\":1,\"app_id\":777}");
        respond(KAKAO_USER_URL, "{\"id\":1,\"kakao_account\":{\"email\":\"a@b.c\"}}");

        assertThat(kakao("777").verify("token").getProviderId()).isEqualTo("1");
    }

    @Test
    void kakao_rejectsTokenIssuedForAnotherApp() {
        respond(KAKAO_TOKEN_URL, "{\"id\":1,\"app_id\":666}");

        assertInvalid(() -> kakao("777").verify("token"));
    }

    private void respond(String url, String body) {
        server.expect(requestTo(url)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    private String googleClaims(String aud, String emailField) {
        return "{\"sub\":\"google-sub\"," + emailField + "\"aud\":\"" + aud + "\",\"exp\":\"99999999999\"}";
    }

    private GoogleTokenVerifier google(String... clientIds) {
        return new GoogleTokenVerifier(builder.build(), GOOGLE_URL, List.of(clientIds));
    }

    private KakaoTokenVerifier kakao(String appId) {
        return new KakaoTokenVerifier(builder.build(), KAKAO_USER_URL, KAKAO_TOKEN_URL, appId);
    }

    private void assertInvalid(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(AuthErrorCode.INVALID_SOCIAL_TOKEN);
    }
}
