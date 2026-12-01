package com.dasisiheung.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dasisiheung.support.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * 실제 DB 로 휴대폰 인증 → 가입 → 로그인 → 재발급(교체) → 로그아웃 흐름을 검증한다. 테스트 데이터는 롤백된다.
 */
@IntegrationTest
@Transactional
class AuthIntegrationTest {

    private static final String PASSWORD = "password123";
    private static final String PHONE = "010-1234-5678";
    private static final String OTP_CODE = "123456";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("가입 → 로그인 → 재발급하면 이전 리프레시 토큰은 쓸 수 없고, 로그아웃하면 새 토큰도 폐기된다")
    void fullTokenLifecycle() throws Exception {
        String email = uniqueEmail();
        signup(email, "PROVIDER");

        JsonNode login = postJson("/api/v1/auth/login", """
                {"email": "%s", "password": "%s"}
                """.formatted(email.toUpperCase(), PASSWORD));
        String firstRefreshToken = login.at("/data/refreshToken").asText();

        JsonNode refreshed = postJson("/api/v1/auth/refresh", refreshBody(firstRefreshToken));
        String secondRefreshToken = refreshed.at("/data/refreshToken").asText();

        mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(firstRefreshToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));

        mockMvc.perform(post("/api/v1/auth/logout").contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(secondRefreshToken)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(secondRefreshToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("같은 이메일(대소문자만 다름)로 다시 가입하면 409")
    void duplicateEmailIgnoringCase() throws Exception {
        String email = uniqueEmail();
        signup(email, "USER");

        mockMvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody(email.toUpperCase(), "USER", verifyPhone(PHONE))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DUPLICATE_EMAIL"));
    }

    @Test
    @DisplayName("관리자 역할로 가입하면 400 ROLE_NOT_ALLOWED")
    void adminSignupRejected() throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody(uniqueEmail(), "ADMIN", verifyPhone(PHONE))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("ROLE_NOT_ALLOWED"));
    }

    @Test
    @DisplayName("인증번호 발송 → 확인(하이픈 없이) → 가입: 번호 표기가 달라도 같은 번호면 가입된다")
    void phoneVerificationFlow() throws Exception {
        mockMvc.perform(post("/api/v1/auth/phone/otp").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phone": "%s"}
                                """.formatted(PHONE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.phone").value("01012345678"))
                .andExpect(jsonPath("$.data.expiresIn").value(180));

        String token = verifyPhone("01012345678");

        mockMvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody(uniqueEmail(), "USER", token)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("인증번호가 틀리면 400 INVALID_OTP_CODE")
    void wrongOtpCode() throws Exception {
        mockMvc.perform(post("/api/v1/auth/phone/otp/verify").contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody(PHONE, "654321")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_OTP_CODE"));
    }

    @Test
    @DisplayName("인증 토큰 없이 가입하면 400 INVALID_INPUT, 다른 번호로 인증했으면 400 PHONE_VERIFICATION_MISMATCH")
    void signupRequiresVerifiedPhone() throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s", "name": "통합테스트", "phone": "%s", "role": "USER"}
                                """.formatted(uniqueEmail(), PASSWORD, PHONE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.error.fieldErrors[0].field").value("phoneVerificationToken"));

        mockMvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody(uniqueEmail(), "USER", verifyPhone("010-9999-0000"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("PHONE_VERIFICATION_MISMATCH"));

        mockMvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody(uniqueEmail(), "USER", "forged.token.value")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_PHONE_VERIFICATION"));
    }

    @Test
    @DisplayName("위조된 토큰으로 보호된 API 를 호출하면 401 INVALID_TOKEN")
    void forgedTokenRejected() throws Exception {
        mockMvc.perform(get("/api/v1/members/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer forged.token.value"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"));
    }

    @Test
    @DisplayName("공개 API 는 잘못된 토큰이 붙어 있어도 그대로 호출된다")
    void publicApiIgnoresBadToken() throws Exception {
        mockMvc.perform(get("/api/v1/system/ping")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer forged.token.value"))
                .andExpect(status().isOk());
    }

    private void signup(String email, String role) throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody(email, role, verifyPhone(PHONE))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.email").value(email))
                .andExpect(jsonPath("$.data.role").value(role));
    }

    private JsonNode postJson(String url, String body) throws Exception {
        String response = mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response);
    }

    private String verifyPhone(String phone) throws Exception {
        return postJson("/api/v1/auth/phone/otp/verify", verifyBody(phone, OTP_CODE))
                .at("/data/phoneVerificationToken").asText();
    }

    private static String verifyBody(String phone, String code) {
        return """
                {"phone": "%s", "code": "%s"}
                """.formatted(phone, code);
    }

    private static String signupBody(String email, String role, String phoneVerificationToken) {
        return """
                {"email": "%s", "password": "%s", "name": "통합테스트", "phone": "%s",
                 "phoneVerificationToken": "%s", "role": "%s"}
                """.formatted(email, PASSWORD, PHONE, phoneVerificationToken, role);
    }

    private static String refreshBody(String refreshToken) {
        return """
                {"refreshToken": "%s"}
                """.formatted(refreshToken);
    }

    private static String uniqueEmail() {
        return "it-" + UUID.randomUUID() + "@test.dasisiheung.com";
    }
}
