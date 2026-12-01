package com.dasisiheung.dto.auth;

import com.dasisiheung.dto.common.ValidationPatterns;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PhoneOtpVerifyRequest(
        @Schema(description = "휴대폰 번호 (하이픈 선택)", example = "010-1234-5678")
        @NotBlank @Pattern(regexp = ValidationPatterns.MOBILE_PHONE, message = ValidationPatterns.MOBILE_PHONE_MESSAGE)
        String phone,

        @Schema(description = "인증번호 (숫자 6자리)", example = "123456")
        @NotBlank @Pattern(regexp = ValidationPatterns.OTP_CODE, message = ValidationPatterns.OTP_CODE_MESSAGE)
        String code
) {
}
