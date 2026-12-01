package com.dasisiheung.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dasisiheung.config.ClockConfig;
import com.dasisiheung.entity.member.Role;
import com.dasisiheung.exception.BusinessException;
import com.dasisiheung.exception.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PhoneVerificationTokenProviderTest {

    private static final String SECRET = "test-only-jwt-secret-key-for-dasi-siheung-0123456789";
    private static final Instant ISSUED_AT = Instant.parse("2026-10-20T12:00:00Z");
    private static final String PHONE = "01012345678";

    private final JwtProperties jwtProperties = new JwtProperties(SECRET, null, null);
    private final PhoneVerificationProperties properties = new PhoneVerificationProperties(null, null, null);

    @Test
    @DisplayName("발급한 토큰에서 인증한 번호를 그대로 꺼낸다")
    void issueAndParse() {
        PhoneVerificationTokenProvider provider = providerAt(ISSUED_AT);

        assertThat(provider.parsePhone(provider.issue(PHONE))).isEqualTo(PHONE);
        assertThat(provider.validity()).isEqualTo(Duration.ofMinutes(10));
    }

    @Test
    @DisplayName("유효 시간(10분)이 지나면 INVALID_PHONE_VERIFICATION")
    void expired() {
        String token = providerAt(ISSUED_AT).issue(PHONE);
        PhoneVerificationTokenProvider later = providerAt(ISSUED_AT.plus(Duration.ofMinutes(11)));

        assertThatThrownBy(() -> later.parsePhone(token))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_PHONE_VERIFICATION);
    }

    @Test
    @DisplayName("다른 키로 서명했거나 형식이 깨진 토큰은 INVALID_PHONE_VERIFICATION")
    void forged() {
        JwtProperties otherKey = new JwtProperties("another-secret-key-another-secret-key-0000", null, null);
        String forged = new PhoneVerificationTokenProvider(otherKey, properties, fixed(ISSUED_AT)).issue(PHONE);
        PhoneVerificationTokenProvider provider = providerAt(ISSUED_AT);

        assertThatThrownBy(() -> provider.parsePhone(forged))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_PHONE_VERIFICATION);
        assertThatThrownBy(() -> provider.parsePhone("not.a.jwt"))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_PHONE_VERIFICATION);
    }

    @Test
    @DisplayName("로그인 액세스 토큰과 휴대폰 인증 토큰은 서로 바꿔 쓸 수 없다")
    void notInterchangeableWithAccessToken() {
        Clock clock = fixed(ISSUED_AT);
        JwtTokenProvider accessTokenProvider = new JwtTokenProvider(jwtProperties, clock);
        PhoneVerificationTokenProvider provider = new PhoneVerificationTokenProvider(jwtProperties, properties, clock);

        String accessToken = accessTokenProvider.createAccessToken(1L, Role.USER);
        String verificationToken = provider.issue(PHONE);

        assertThatThrownBy(() -> provider.parsePhone(accessToken))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_PHONE_VERIFICATION);
        assertThatThrownBy(() -> accessTokenProvider.parseAccessToken(verificationToken))
                .isInstanceOf(InvalidJwtException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_TOKEN);
    }

    @Test
    @DisplayName("설정을 비우면 인증번호 123456 · 입력 3분 · 토큰 10분")
    void defaultProperties() {
        assertThat(properties.fixedCode()).isEqualTo("123456");
        assertThat(properties.codeValidity()).isEqualTo(Duration.ofMinutes(3));
        assertThat(properties.tokenValidity()).isEqualTo(Duration.ofMinutes(10));
        assertThat(new PhoneVerificationProperties("  ", null, null).fixedCode()).isEqualTo("123456");
    }

    @Test
    @DisplayName("인증번호 설정이 숫자 6자리가 아니면 기동 단계에서 거부한다")
    void rejectsInvalidFixedCode() {
        assertThatThrownBy(() -> new PhoneVerificationProperties("12345", null, null))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new PhoneVerificationProperties("abcdef", null, null))
                .isInstanceOf(IllegalStateException.class);
    }

    private PhoneVerificationTokenProvider providerAt(Instant now) {
        return new PhoneVerificationTokenProvider(jwtProperties, properties, fixed(now));
    }

    private static Clock fixed(Instant now) {
        return Clock.fixed(now, ClockConfig.SERVICE_ZONE);
    }
}
