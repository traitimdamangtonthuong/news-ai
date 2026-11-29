package com.newsai.news_ai.subscription;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

import jakarta.mail.internet.MimeMessage;

@SpringBootTest
class MailSmokeTest {

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String smtpUsername;

    @Value("${spring.mail.password:}")
    private String smtpPassword;

    @Test
    void shouldSendHtmlTestEmailWhenCredentialsConfigured() throws Exception {
        Assumptions.assumeTrue(
                smtpUsername != null && !smtpUsername.isBlank()
                        && smtpPassword != null && !smtpPassword.isBlank(),
                "Bỏ qua MailSmokeTest vì chưa thiết lập SMTP_USERNAME / SMTP_APP_PASSWORD"
        );

        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(
                message,
                true,
                StandardCharsets.UTF_8.name()
        );

        helper.setFrom(smtpUsername);
        helper.setTo(smtpUsername);
        helper.setSubject("[News AI] Kiểm tra kết nối SMTP Gmail thành công");

        String htmlContent = """
                <div style="font-family: Arial, sans-serif; max-width: 520px; margin: 0 auto; padding: 20px; border: 1px solid #e2e8f0; border-radius: 8px;">
                    <h2 style="color: #1d4ed8; margin-top: 0;">News AI — Kết nối SMTP hoạt động!</h2>
                    <p>Email này xác nhận cấu hình <strong>JavaMailSender</strong> và <strong>Gmail App Password</strong> của hệ thống đã hoạt động chính xác.</p>
                    <p style="color: #475569; font-size: 13px;">Thời gian gửi: %s</p>
                </div>
                """.formatted(LocalDateTime.now());

        helper.setText(htmlContent, true);
        mailSender.send(message);
    }
}