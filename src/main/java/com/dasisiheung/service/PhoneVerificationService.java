package com.dasisiheung.service;

import com.dasisiheung.dto.auth.PhoneOtpSendRequest;
import com.dasisiheung.dto.auth.PhoneOtpSendResponse;
import com.dasisiheung.dto.auth.PhoneOtpVerifyRequest;
import com.dasisiheung.dto.auth.PhoneVerificationResponse;
import com.dasisiheung.entity.member.Member;
import com.dasisiheung.exception.BusinessException;
import com.dasisiheung.exception.ErrorCode;
import com.dasisiheung.security.PhoneVerificationProperties;
import com.dasisiheung.security.PhoneVerificationTokenProvider;
import com.dasisiheung.sms.SmsSender;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 회원가입 휴대폰 인증: 인증번호 발송 → 확인 → 인증 토큰 발급 → 가입할 때 토큰 확인.
 * <p>
 * 시연용으로 인증번호는 설정의 고정값(기본 123456)이고, 문자는 로그로만 남긴다. 서버는 아무것도 저장하지 않는다.
 */
@Service
@RequiredArgsConstructor
public class PhoneVerificationService {

    private static final String MESSAGE_FORMAT = "[다시, 시흥] 인증번호 [%s]를 입력해 주세요.";

    private final SmsSender smsSender;
    private final PhoneVerificationTokenProvider tokenProvider;
    private final PhoneVerificationProperties properties;

    public PhoneOtpSendResponse send(PhoneOtpSendRequest request) {
        String phone = Member.normalizePhone(request.phone());
        smsSender.send(phone, MESSAGE_FORMAT.formatted(properties.fixedCode()));
        return new PhoneOtpSendResponse(phone, properties.codeValidity().toSeconds());
    }

    /**
     * @throws BusinessException 인증번호가 틀리면 INVALID_OTP_CODE
     */
    public PhoneVerificationResponse verify(PhoneOtpVerifyRequest request) {
        if (!matchesCode(request.code())) {
            throw new BusinessException(ErrorCode.INVALID_OTP_CODE);
        }
        String token = tokenProvider.issue(Member.normalizePhone(request.phone()));
        return new PhoneVerificationResponse(token, tokenProvider.validity().toSeconds());
    }

    /**
     * 인증 토큰이 이 번호로 발급됐는지 확인한다. (번호는 하이픈 유무와 상관없이 비교)
     *
     * @throws BusinessException 토큰이 만료 · 위조됐으면 INVALID_PHONE_VERIFICATION,
     *                           인증한 번호와 다르면 PHONE_VERIFICATION_MISMATCH
     */
    public void validateVerified(String phoneVerificationToken, String phone) {
        String verifiedPhone = tokenProvider.parsePhone(phoneVerificationToken);
        if (!verifiedPhone.equals(Member.normalizePhone(phone))) {
            throw new BusinessException(ErrorCode.PHONE_VERIFICATION_MISMATCH);
        }
    }

    private boolean matchesCode(String code) {
        return MessageDigest.isEqual(properties.fixedCode().getBytes(StandardCharsets.UTF_8),
                code.getBytes(StandardCharsets.UTF_8));
    }
}
