package com.dasisiheung.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

public record PhoneVerificationResponse(
        @Schema(description = "휴대폰 인증 토큰. 회원가입 요청의 phoneVerificationToken 에 그대로 넣는다")
        String phoneVerificationToken,
        @Schema(description = "인증 토큰 유효 시간(초). 이 안에 가입을 마쳐야 한다", example = "600")
        long expiresIn
) {
}
