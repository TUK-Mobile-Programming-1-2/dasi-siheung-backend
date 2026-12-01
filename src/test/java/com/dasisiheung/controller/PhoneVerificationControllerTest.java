package com.dasisiheung.controller;

import static com.dasisiheung.support.ApiDocumentation.document;
import static com.dasisiheung.support.ApiDocumentation.error;
import static com.dasisiheung.support.ApiDocumentation.resource;
import static com.dasisiheung.support.ApiDocumentation.success;
import static com.dasisiheung.support.ApiDocumentation.validationError;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.post;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.requestFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dasisiheung.dto.auth.PhoneOtpSendRequest;
import com.dasisiheung.dto.auth.PhoneOtpSendResponse;
import com.dasisiheung.dto.auth.PhoneOtpVerifyRequest;
import com.dasisiheung.dto.auth.PhoneVerificationResponse;
import com.dasisiheung.exception.BusinessException;
import com.dasisiheung.exception.ErrorCode;
import com.dasisiheung.service.PhoneVerificationService;
import com.dasisiheung.support.ApiDocsTest;
import com.dasisiheung.support.ApiDocsTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@ApiDocsTest(PhoneVerificationController.class)
class PhoneVerificationControllerTest extends ApiDocsTestSupport {

    private static final String TAG = "Auth";
    private static final String VERIFICATION_TOKEN = "eyJhbGciOiJIUzI1NiJ9.phone-verification.example";

    @MockitoBean
    private PhoneVerificationService phoneVerificationService;

    @Test
    @DisplayName("인증번호 발송: 로그인 없이 호출하고, 숫자만 남긴 번호와 입력 제한 시간을 반환한다")
    void send() throws Exception {
        given(phoneVerificationService.send(any(PhoneOtpSendRequest.class)))
                .willReturn(new PhoneOtpSendResponse("01012345678", 180));

        mockMvc.perform(post("/api/v1/auth/phone/otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new PhoneOtpSendRequest("010-1234-5678"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.phone").value("01012345678"))
                .andExpect(jsonPath("$.data.expiresIn").value(180))
                .andDo(document("auth-phone-otp-send",
                        resource(TAG, "휴대폰 인증번호 발송", "회원가입 전에 호출합니다. 시연용이라 문자는 실제로 보내지 않고, "
                                + "인증번호는 항상 고정값(기본 123456)입니다. 다시 보내도 같은 번호입니다."),
                        requestFields(
                                fieldWithPath("phone").type(JsonFieldType.STRING).description("휴대폰 번호 (하이픈 선택)")),
                        responseFields(success(
                                fieldWithPath("data.phone").type(JsonFieldType.STRING).description("인증번호를 보낸 번호 (숫자만)"),
                                fieldWithPath("data.expiresIn").type(JsonFieldType.NUMBER)
                                        .description("인증번호 입력 제한 시간(초). 앱 타이머용")))));
    }

    @Test
    @DisplayName("인증번호 발송: 휴대폰 번호 형식이 아니면 400 INVALID_INPUT")
    void sendWithInvalidPhone() throws Exception {
        mockMvc.perform(post("/api/v1/auth/phone/otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new PhoneOtpSendRequest("02-123-4567"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.error.fieldErrors[0].field").value("phone"))
                .andDo(document("auth-phone-otp-send-invalid",
                        resource(TAG, "휴대폰 인증번호 발송", "휴대폰 번호 형식 오류 예시"),
                        responseFields(validationError())));
        then(phoneVerificationService).should(never()).send(any());
    }

    @Test
    @DisplayName("인증번호 확인: 맞으면 회원가입에 쓸 인증 토큰을 반환한다")
    void verify() throws Exception {
        given(phoneVerificationService.verify(any(PhoneOtpVerifyRequest.class)))
                .willReturn(new PhoneVerificationResponse(VERIFICATION_TOKEN, 600));

        mockMvc.perform(post("/api/v1/auth/phone/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new PhoneOtpVerifyRequest("010-1234-5678", "123456"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.phoneVerificationToken").value(VERIFICATION_TOKEN))
                .andExpect(jsonPath("$.data.expiresIn").value(600))
                .andDo(document("auth-phone-otp-verify",
                        resource(TAG, "휴대폰 인증번호 확인", "맞으면 phoneVerificationToken 을 줍니다. "
                                + "회원가입 요청에 같은 phone 과 함께 넣으세요. 틀리면 400 INVALID_OTP_CODE 입니다."),
                        requestFields(
                                fieldWithPath("phone").type(JsonFieldType.STRING).description("휴대폰 번호 (하이픈 선택)"),
                                fieldWithPath("code").type(JsonFieldType.STRING).description("인증번호 (숫자 6자리)")),
                        responseFields(success(
                                fieldWithPath("data.phoneVerificationToken").type(JsonFieldType.STRING)
                                        .description("휴대폰 인증 토큰. 회원가입의 phoneVerificationToken 에 넣는다"),
                                fieldWithPath("data.expiresIn").type(JsonFieldType.NUMBER)
                                        .description("인증 토큰 유효 시간(초). 이 안에 가입해야 한다")))));
    }

    @Test
    @DisplayName("인증번호 확인: 틀리면 400 INVALID_OTP_CODE")
    void verifyWithWrongCode() throws Exception {
        given(phoneVerificationService.verify(any(PhoneOtpVerifyRequest.class)))
                .willThrow(new BusinessException(ErrorCode.INVALID_OTP_CODE));

        mockMvc.perform(post("/api/v1/auth/phone/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new PhoneOtpVerifyRequest("010-1234-5678", "654321"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_OTP_CODE"))
                .andDo(document("auth-phone-otp-verify-wrong-code",
                        resource(TAG, "휴대폰 인증번호 확인", "인증번호가 틀린 예시"),
                        responseFields(error())));
    }

    @Test
    @DisplayName("인증번호 확인: 숫자 6자리가 아니면 400 INVALID_INPUT")
    void verifyWithMalformedCode() throws Exception {
        mockMvc.perform(post("/api/v1/auth/phone/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new PhoneOtpVerifyRequest("010-1234-5678", "12ab"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.error.fieldErrors[0].field").value("code"));
        then(phoneVerificationService).should(never()).verify(any());
    }
}
