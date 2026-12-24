package com.growthon.gonggwasa.domain.auth.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** 비밀번호 재설정 메일 발송. 보내는 주소가 없으면 꺼진 상태다. */
@Slf4j
@Component
public class ResetMailer {
    private final JavaMailSender sender;
    private final String from;

    public ResetMailer(JavaMailSender sender, @Value("${app.mail.from:}") String from) {
        this.sender = sender;
        this.from = from;
    }

    public boolean enabled() {
        return !from.isBlank();
    }

    /** 실패해도 호출한 쪽에 알리지 않는다. 계정이 있는지 응답으로 드러나지 않게 하려는 것이다. */
    public void sendResetLink(String to, String nickname, String link, long validMinutes) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject("[공과사] 비밀번호 재설정 링크");
            message.setText(nickname + "님, 안녕하세요.\n\n"
                    + "아래 링크에서 새 비밀번호를 정해 주세요. 링크는 " + validMinutes + "분 동안, 한 번만 쓸 수 있어요.\n\n"
                    + link + "\n\n"
                    + "비밀번호 재설정을 요청하지 않았다면 이 메일을 무시하세요. 비밀번호는 바뀌지 않아요.\n");
            sender.send(message);
        } catch (Exception e) {
            log.warn("비밀번호 재설정 메일을 보내지 못했습니다: {}", e.getClass().getSimpleName());
        }
    }
}
