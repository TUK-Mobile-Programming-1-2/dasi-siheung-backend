package com.dasisiheung.security;

import java.time.Duration;
import java.util.regex.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 회원가입 휴대폰 인증 설정. 시연용이라 문자를 실제로 보내지 않고 고정 인증번호를 쓴다.
 *
 * @param fixedCode     인증번호 (숫자 6자리, 기본 123456). 환경 변수 OTP_FIXED_CODE 로 바꿀 수 있다
 * @param codeValidity  앱이 인증번호 입력 타이머로 쓰는 시간 (기본 3분). 번호가 고정이라 서버는 검사하지 않는다
 * @param tokenValidity 인증 완료 토큰 유효 시간 (기본 10분). 이 안에 가입을 마쳐야 한다
 */
@ConfigurationProperties(prefix = "app.phone-verification")
public record PhoneVerificationProperties(String fixedCode, Duration codeValidity, Duration tokenValidity) {

    private static final Pattern CODE_PATTERN = Pattern.compile("\\d{6}");
    private static final String DEFAULT_FIXED_CODE = "123456";
    private static final Duration DEFAULT_CODE_VALIDITY = Duration.ofMinutes(3);
    private static final Duration DEFAULT_TOKEN_VALIDITY = Duration.ofMinutes(10);

    public PhoneVerificationProperties {
        fixedCode = fixedCode == null || fixedCode.isBlank() ? DEFAULT_FIXED_CODE : fixedCode.strip();
        if (!CODE_PATTERN.matcher(fixedCode).matches()) {
            throw new IllegalStateException("app.phone-verification.fixed-code(환경 변수 OTP_FIXED_CODE)는 숫자 6자리여야 합니다.");
        }
        codeValidity = codeValidity == null ? DEFAULT_CODE_VALIDITY : codeValidity;
        tokenValidity = tokenValidity == null ? DEFAULT_TOKEN_VALIDITY : tokenValidity;
    }
}
