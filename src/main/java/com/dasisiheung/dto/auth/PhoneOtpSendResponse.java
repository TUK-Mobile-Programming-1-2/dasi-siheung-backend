package com.dasisiheung.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

public record PhoneOtpSendResponse(
        @Schema(description = "인증번호를 보낸 휴대폰 번호 (숫자만)", example = "01012345678") String phone,
        @Schema(description = "인증번호 입력 제한 시간(초). 앱 타이머용", example = "180") long expiresIn
) {
}
