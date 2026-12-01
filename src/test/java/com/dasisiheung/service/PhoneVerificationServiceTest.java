package com.dasisiheung.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dasisiheung.dto.auth.PhoneOtpSendRequest;
import com.dasisiheung.dto.auth.PhoneOtpVerifyRequest;
import com.dasisiheung.exception.ErrorCode;
import com.dasisiheung.security.JwtProperties;
import com.dasisiheung.security.PhoneVerificationProperties;
import com.dasisiheung.security.PhoneVerificationTokenProvider;
import com.dasisiheung.sms.SmsSender;
import com.dasisiheung.support.FixedClockConfig;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class PhoneVerificationServiceTest {

    private static final String SECRET = "test-only-jwt-secret-key-for-dasi-siheung-0123456789";
    private static final String CODE = "123456";

    private final RecordingSmsSender smsSender = new RecordingSmsSender();
    private PhoneVerificationService service;

    @BeforeEach
    void setUp() {
        PhoneVerificationProperties properties = new PhoneVerificationProperties(CODE, null, null);
        PhoneVerificationTokenProvider tokenProvider = new PhoneVerificationTokenProvider(
                new JwtProperties(SECRET, null, null), properties, FixedClockConfig.fixedClock());
        service = new PhoneVerificationService(smsSender, tokenProvider, properties);
    }

    @Nested
    @DisplayName("인증번호 발송")
    class Send {

        @Test
        @DisplayName("번호를 숫자만 남겨 고정 인증번호 문자를 보내고, 입력 제한 시간(180초)을 돌려준다")
        void sendsFixedCode() {
            var response = service.send(new PhoneOtpSendRequest("010-1234-5678"));

            assertThat(response.phone()).isEqualTo("01012345678");
            assertThat(response.expiresIn()).isEqualTo(180);
            assertThat(smsSender.sent).containsExactly("01012345678 [다시, 시흥] 인증번호 [123456]를 입력해 주세요.");
        }
    }

    @Nested
    @DisplayName("인증번호 확인")
    class Verify {

        @Test
        @DisplayName("맞으면 10분짜리 인증 토큰을 준다")
        void success() {
            var response = service.verify(new PhoneOtpVerifyRequest("010-1234-5678", CODE));

            assertThat(response.phoneVerificationToken()).isNotBlank();
            assertThat(response.expiresIn()).isEqualTo(600);
        }

        @Test
        @DisplayName("틀리면 INVALID_OTP_CODE")
        void wrongCode() {
            assertThatThrownBy(() -> service.verify(new PhoneOtpVerifyRequest("010-1234-5678", "654321")))
                    .extracting("errorCode").isEqualTo(ErrorCode.INVALID_OTP_CODE);
        }
    }

    @Nested
    @DisplayName("가입 전 인증 확인")
    class ValidateVerified {

        @Test
        @DisplayName("인증한 번호면 하이픈 유무와 상관없이 통과한다")
        void samePhone() {
            String token = service.verify(new PhoneOtpVerifyRequest("01012345678", CODE)).phoneVerificationToken();

            assertThatCode(() -> service.validateVerified(token, "010-1234-5678")).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("인증한 번호와 다르면 PHONE_VERIFICATION_MISMATCH")
        void otherPhone() {
            String token = service.verify(new PhoneOtpVerifyRequest("010-1234-5678", CODE)).phoneVerificationToken();

            assertThatThrownBy(() -> service.validateVerified(token, "010-9999-0000"))
                    .extracting("errorCode").isEqualTo(ErrorCode.PHONE_VERIFICATION_MISMATCH);
        }

        @Test
        @DisplayName("토큰이 위조됐으면 INVALID_PHONE_VERIFICATION")
        void forgedToken() {
            assertThatThrownBy(() -> service.validateVerified("forged.token.value", "010-1234-5678"))
                    .extracting("errorCode").isEqualTo(ErrorCode.INVALID_PHONE_VERIFICATION);
        }
    }

    private static final class RecordingSmsSender implements SmsSender {

        private final List<String> sent = new ArrayList<>();

        @Override
        public void send(String phone, String text) {
            sent.add(phone + " " + text);
        }
    }
}
