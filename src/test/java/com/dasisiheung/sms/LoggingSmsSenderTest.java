package com.dasisiheung.sms;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoggingSmsSenderTest {

    @Test
    @DisplayName("로그에는 번호 앞 3자리와 뒤 4자리만 남긴다")
    void masksPhone() {
        assertThat(LoggingSmsSender.mask("01012345678")).isEqualTo("010****5678");
        assertThat(LoggingSmsSender.mask("0101234567")).isEqualTo("010***4567");
        assertThat(LoggingSmsSender.mask("0101234")).isEqualTo("***");
        assertThat(LoggingSmsSender.mask(null)).isEqualTo("***");
    }
}
