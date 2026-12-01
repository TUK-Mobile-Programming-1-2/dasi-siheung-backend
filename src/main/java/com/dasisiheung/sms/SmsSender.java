package com.dasisiheung.sms;

/**
 * 문자 발송. 지금은 시연용으로 로그만 남기는 {@link LoggingSmsSender} 하나뿐이다.
 * 실제 SMS 서비스를 붙일 때 이 인터페이스의 구현만 바꾸면 된다.
 */
public interface SmsSender {

    /**
     * @param phone 숫자만 남긴 휴대폰 번호
     * @param text  문자 내용
     */
    void send(String phone, String text);
}
