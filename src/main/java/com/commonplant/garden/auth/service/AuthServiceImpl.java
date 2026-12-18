package com.commonplant.garden.auth.service;

import com.commonplant.garden.auth.dto.AuthRequest;
import com.commonplant.garden.auth.dto.AuthResponse;
import com.commonplant.garden.auth.exception.AuthErrorCode;
import com.commonplant.garden.auth.service.social.GoogleTokenVerifier;
import com.commonplant.garden.auth.service.social.KakaoTokenVerifier;
import com.commonplant.garden.auth.service.social.SocialUserInfo;
import com.commonplant.garden.common.exception.BusinessException;
import com.commonplant.garden.common.util.IdUtil;
import com.commonplant.garden.common.util.JwtUtil;
import com.commonplant.garden.s3.service.S3Service;
import com.commonplant.garden.user.entity.User;
import com.commonplant.garden.user.entity.UserRepository;
import com.commonplant.garden.user.enums.Provider;
import com.commonplant.garden.user.enums.UserStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthServiceImpl implements AuthService {

    private final GoogleTokenVerifier googleTokenVerifier;
    private final KakaoTokenVerifier kakaoTokenVerifier;
    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;
    private final ImageService imageService;

    /**
     * 소셜 로그인
     * - 기존 유저: JWT 토큰 즉시 발급
     * - 신규 유저: signupToken 발급 (유저 미생성) → /auth/register 로 이동
     * 소셜 제공자 응답을 기다리는 동안 DB 커넥션을 잡지 않도록 트랜잭션 없이 실행하고,
     * Refresh Token 저장만 save() 의 트랜잭션으로 처리한다.
     */
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Object login(AuthRequest.Login request) {
        SocialUserInfo socialUser = verifySocialToken(request.getProvider(), request.getToken());
        log.info("{} login verify: providerId={}", request.getProvider(), socialUser.getProviderId());

        return userRepository
                .findByProviderAndProviderIdAndStatus(request.getProvider(), socialUser.getProviderId(), UserStatus.ACTIVE)
                .map(user -> {
                    String accessToken  = jwtUtil.generateAccessToken(user.getNanoId());
                    String refreshToken = jwtUtil.generateRefreshToken(user.getNanoId());
                    user.updateRefreshToken(refreshToken);
                    userRepository.save(user);
                    return (Object) AuthResponse.LoginSuccess.builder()
                            .isNewUser(false)
                            .accessToken(accessToken)
                            .refreshToken(refreshToken)
                            .build();
                })
                .orElseGet(() -> {
                    if (userRepository.existsByEmail(socialUser.getEmail())) {
                        throw new BusinessException(AuthErrorCode.DUPLICATE_EMAIL);
                    }
                    String signupToken = jwtUtil.generateSignupToken(
                            socialUser.getProviderId(),
                            request.getProvider().name(),
                            socialUser.getEmail()
                    );
                    return AuthResponse.LoginFailed.builder()
                            .isNewUser(true)
                            .signupToken(signupToken)
                            .suggestedName(socialUser.getName())
                            .suggestedImgUrl(socialUser.getProfileImageUrl())
                            .build();
                });
    }

    /**
     * 회원가입 완료
     * signupToken 검증 후 사용자 입력 정보로 유저 생성 → JWT 발급
     */
    @Override
    @Transactional
    public AuthResponse.RegisterResponse register(AuthRequest.RegisterRequest request, MultipartFile image) {
        JwtUtil.SignupTokenInfo info = jwtUtil.getSignupInfo(request.getSignupToken());
        String providerId = info.providerId();
        Provider provider = Provider.from(info.provider());
        String email      = info.email();
        String genNanoId = IdUtil.generateNanoId();

        // signupToken 재사용 방지: 이미 가입된 경우 차단
        if (userRepository.existsByProviderAndProviderId(provider, providerId)) {
            throw new BusinessException(AuthErrorCode.ALREADY_REGISTERED);
        }
        if (userRepository.existsByEmail(email)) {
            throw new BusinessException(AuthErrorCode.DUPLICATE_EMAIL);
        }


        /** 사용자 정보 저장 **/
        User user = User.builder()
                .nanoId(genNanoId)
                .name(request.getName())
                .email(email)
                .provider(provider)
                .providerId(providerId)
                .introduction(request.getIntroduction())
                .build();
        userRepository.save(user);

        /** 이미지는 저장된 활성 사용자만 업로드할 수 있어 사용자를 먼저 저장한다. **/
        String imageKey = imageService.uploadImage(user.getNanoId(), ImagePath.user(user.getNanoId()), image);
        user.updateImageKey(imageKey);
        userRepository.save(user);

        String accessToken  = jwtUtil.generateAccessToken(user.getNanoId());
        String refreshToken = jwtUtil.generateRefreshToken(user.getNanoId());
        user.updateRefreshToken(refreshToken);

        return AuthResponse.RegisterResponse.builder()
                .isNewUser(true)
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .build();
    }

    /**
     * Refresh Token 검증 후 Access Token 재발급.
     * Refresh Token의 만료가 임박한 경우에만 함께 교체한다.
     */
    @Override
    @Transactional
    public AuthResponse.RefreshResponse refresh(AuthRequest.Refresh request) {
        JwtUtil.RefreshTokenInfo tokenInfo = jwtUtil.getRefreshTokenInfo(request.getRefreshToken());
        User user = userRepository.findByNanoIdAndStatus(tokenInfo.nanoId(), UserStatus.ACTIVE)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.USER_NOT_FOUND));

        if (!Objects.equals(user.getRefreshToken(), request.getRefreshToken())) {
            throw new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN);
        }

        String newRefreshToken = null;
        if (jwtUtil.isRefreshTokenRenewalRequired(tokenInfo)) {
            newRefreshToken = jwtUtil.generateRefreshToken(user.getNanoId());
            user.updateRefreshToken(newRefreshToken);
        }

        return AuthResponse.RefreshResponse.builder()
                .accessToken(jwtUtil.generateAccessToken(user.getNanoId()))
                .refreshToken(newRefreshToken)
                .build();
    }

    // ── helper ──────────────────────────────────────────────────────

    private SocialUserInfo verifySocialToken(Provider provider, String token) {
        return switch (provider) {
            case GOOGLE -> googleTokenVerifier.verify(token);
            case KAKAO  -> kakaoTokenVerifier.verify(token);
            default     -> throw new BusinessException(AuthErrorCode.UNSUPPORTED_PROVIDER);
        };
    }

    // -- S3 helper Method---------------------------------------------
    private String uploadImageIfPresent(String nanoId, MultipartFile image) {
        if (image == null || image.isEmpty()) {
            return null;
        }
        return s3Service.uploadImage(nanoId, image).getKey();
    }
}
