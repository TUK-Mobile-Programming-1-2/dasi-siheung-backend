package com.dasisiheung.controller;

import com.dasisiheung.dto.auth.PhoneOtpSendRequest;
import com.dasisiheung.dto.auth.PhoneOtpSendResponse;
import com.dasisiheung.dto.auth.PhoneOtpVerifyRequest;
import com.dasisiheung.dto.auth.PhoneVerificationResponse;
import com.dasisiheung.dto.common.ApiResult;
import com.dasisiheung.service.PhoneVerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Auth", description = "회원가입 · 로그인 · 토큰")
@RestController
@RequestMapping("/api/v1/auth/phone/otp")
@RequiredArgsConstructor
public class PhoneVerificationController {

    private final PhoneVerificationService phoneVerificationService;

    @Operation(summary = "휴대폰 인증번호 발송",
            description = "시연용: 문자를 실제로 보내지 않습니다. 인증번호는 항상 고정값(기본 123456)입니다.")
    @PostMapping
    public ApiResult<PhoneOtpSendResponse> send(@Valid @RequestBody PhoneOtpSendRequest request) {
        return ApiResult.ok(phoneVerificationService.send(request));
    }

    @Operation(summary = "휴대폰 인증번호 확인",
            description = "맞으면 회원가입에 넣을 phoneVerificationToken(10분)을 줍니다. 틀리면 400 INVALID_OTP_CODE 입니다.")
    @PostMapping("/verify")
    public ApiResult<PhoneVerificationResponse> verify(@Valid @RequestBody PhoneOtpVerifyRequest request) {
        return ApiResult.ok(phoneVerificationService.verify(request));
    }
}
