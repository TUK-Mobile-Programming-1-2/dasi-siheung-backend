package com.dasisiheung.security;

import com.dasisiheung.exception.BusinessException;
import com.dasisiheung.exception.ErrorCode;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * 휴대폰 인증 완료 토큰(JWT, HS256)을 발급 · 검증한다. 서버에 저장하지 않는다.
 * <pre>
 * aud   = phone-verification
 * phone = 인증한 휴대폰 번호 (숫자만)
 * </pre>
 * 로그인 비밀 키(app.jwt.secret)에서 이 용도의 키를 따로 뽑아 서명하므로, 액세스 토큰과 서로 바꿔 쓸 수 없다.
 * <p>
 * 저장하지 않으므로 유효 시간 안에서는 여러 번 쓸 수 있다. (시연 범위의 제약 — 실제 SMS 를 붙이면 1회용으로 바꾼다)
 */
@Component
public class PhoneVerificationTokenProvider {

    private static final String AUDIENCE = "phone-verification";
    private static final String PHONE_CLAIM = "phone";
    private static final String KEY_DERIVATION_ALGORITHM = "HmacSHA256";

    private final SecretKey signingKey;
    private final Duration validity;
    private final Clock clock;
    private final JwtParser parser;

    public PhoneVerificationTokenProvider(JwtProperties jwtProperties, PhoneVerificationProperties properties,
                                          Clock clock) {
        this.signingKey = deriveKey(jwtProperties.secret());
        this.validity = properties.tokenValidity();
        this.clock = clock;
        this.parser = Jwts.parser()
                .verifyWith(signingKey)
                .requireAudience(AUDIENCE)
                .clock(() -> Date.from(clock.instant()))
                .build();
    }

    /**
     * @param phone 숫자만 남긴 휴대폰 번호
     */
    public String issue(String phone) {
        Instant now = clock.instant();
        return Jwts.builder()
                .audience().add(AUDIENCE).and()
                .claim(PHONE_CLAIM, phone)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(validity)))
                .signWith(signingKey)
                .compact();
    }

    /**
     * @return 인증한 휴대폰 번호 (숫자만)
     * @throws BusinessException 만료 · 위조 · 다른 용도의 토큰이면 {@link ErrorCode#INVALID_PHONE_VERIFICATION}
     */
    public String parsePhone(String token) {
        String phone;
        try {
            phone = parser.parseSignedClaims(token).getPayload().get(PHONE_CLAIM, String.class);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INVALID_PHONE_VERIFICATION);
        }
        if (phone == null || phone.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_PHONE_VERIFICATION);
        }
        return phone;
    }

    public Duration validity() {
        return validity;
    }

    private static SecretKey deriveKey(String secret) {
        try {
            Mac mac = Mac.getInstance(KEY_DERIVATION_ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), KEY_DERIVATION_ALGORITHM));
            return Keys.hmacShaKeyFor(mac.doFinal(AUDIENCE.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("휴대폰 인증 토큰 서명 키를 만들지 못했습니다.", e);
        }
    }
}
