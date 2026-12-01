package com.dasisiheung.sms;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** 문자를 실제로 보내지 않고 무엇을 보냈을지 로그로만 남긴다. 로그에는 번호 가운데를 가린다. */
@Slf4j
@Component
public class LoggingSmsSender implements SmsSender {

    private static final int VISIBLE_PREFIX = 3;
    private static final int VISIBLE_SUFFIX = 4;

    @Override
    public void send(String phone, String text) {
        log.info("문자(로그만) {}: {}", mask(phone), text);
    }

    static String mask(String phone) {
        if (phone == null || phone.length() <= VISIBLE_PREFIX + VISIBLE_SUFFIX) {
            return "***";
        }
        int hidden = phone.length() - VISIBLE_PREFIX - VISIBLE_SUFFIX;
        return phone.substring(0, VISIBLE_PREFIX) + "*".repeat(hidden) + phone.substring(phone.length() - VISIBLE_SUFFIX);
    }
}
