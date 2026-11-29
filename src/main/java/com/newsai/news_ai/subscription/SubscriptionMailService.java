package com.newsai.news_ai.subscription;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.Nullable;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import jakarta.mail.internet.MimeMessage;

@Service
public class SubscriptionMailService {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionMailService.class);

    public record DigestArticleItem(Long id, String title, String categoryName) {}

    private final JavaMailSender mailSender;
    private final String fromEmail;
    private final String publicBaseUrl;
    private final String frontendBaseUrl;

    public SubscriptionMailService(
            @Nullable JavaMailSender mailSender,
            @Value("${app.mail.from:}") String fromEmail,
            @Value("${app.public-base-url:http://localhost:8080}") String publicBaseUrl,
            @Value("${app.frontend-base-url:http://localhost:5173}") String frontendBaseUrl) {
        this.mailSender = mailSender;
        this.fromEmail = fromEmail;
        this.publicBaseUrl = publicBaseUrl;
        this.frontendBaseUrl = frontendBaseUrl;
    }

    @Async("mailExecutor")
    public void sendConfirmationEmail(String toEmail, String categoryName, String rawConfirmToken) {
        if (mailSender == null || fromEmail == null || fromEmail.isBlank()) {
            log.warn("SMTP chưa được cấu hình, bỏ qua gửi email xác nhận tới {}", toEmail);
            return;
        }

        String confirmUrl = publicBaseUrl + "/api/subscriptions/confirm?token=" + rawConfirmToken;
        String safeCategory = HtmlUtils.htmlEscape(categoryName);

        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 540px; margin: 0 auto; padding: 24px; border: 1px solid #e2e8f0; border-radius: 10px; color: #1e293b;">
                    <h2 style="margin-top: 0; color: #1d4ed8;">Xác nhận đăng ký nhận tin</h2>
                    <p>Bạn vừa yêu cầu nhận thông báo bài viết mới thuộc chuyên mục <strong>%s</strong> trên <strong>News AI</strong>.</p>
                    <p style="margin: 24px 0;">
                        <a href="%s" style="display: inline-block; padding: 12px 22px; background-color: #2563eb; color: #ffffff; text-decoration: none; border-radius: 6px; font-weight: bold;">
                            Xác nhận địa chỉ email
                        </a>
                    </p>
                    <p style="font-size: 13px; color: #64748b;">Liên kết hết hạn sau 24 giờ. Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email.</p>
                </div>
                """.formatted(safeCategory, confirmUrl);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject("[News AI] Xác nhận nhận tin mới chuyên mục " + categoryName);
            helper.setText(html, true);
            mailSender.send(message);
            log.info("Đã gửi email xác nhận đăng ký tới {}", toEmail);
        } catch (Exception e) {
            log.error("Không thể gửi email xác nhận tới {}: {}", toEmail, e.getMessage());
        }
    }

    public void sendNewArticlesDigestSync(
            String toEmail,
            String signedUnsubscribeToken,
            List<DigestArticleItem> articles) {
        if (mailSender == null || fromEmail == null || fromEmail.isBlank() || articles.isEmpty()) {
            return;
        }

        String unsubscribeUrl = publicBaseUrl + "/api/subscriptions/unsubscribe?token=" + signedUnsubscribeToken;

        StringBuilder itemsHtml = new StringBuilder();
        int limit = Math.min(articles.size(), 10);
        for (int i = 0; i < limit; i++) {
            DigestArticleItem item = articles.get(i);
            String safeCat = HtmlUtils.htmlEscape(item.categoryName());
            String safeTitle = HtmlUtils.htmlEscape(item.title());
            String articleUrl = frontendBaseUrl + "/articles/" + item.id();

            itemsHtml.append("""
                    <li style="margin-bottom: 14px; line-height: 1.5;">
                        <span style="display: inline-block; font-size: 12px; font-weight: bold; color: #1d4ed8; background: #eff6ff; padding: 2px 8px; border-radius: 4px;">%s</span><br/>
                        <a href="%s" style="color: #0f172a; font-weight: 600; text-decoration: none; font-size: 15px;">%s</a>
                    </li>
                    """.formatted(safeCat, articleUrl, safeTitle));
        }

        String extraNote = articles.size() > 10
                ? "<p style=\"font-size: 13px; color: #475569;\">...và " + (articles.size() - 10) + " bài viết mới khác trên trang chủ News AI.</p>"
                : "";

        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 580px; margin: 0 auto; padding: 24px; border: 1px solid #e2e8f0; border-radius: 10px; color: #1e293b;">
                    <h2 style="margin-top: 0; color: #1d4ed8;">News AI — Có %d bài viết mới</h2>
                    <p>Các bài viết mới vừa được cập nhật trong chuyên mục bạn đang theo dõi:</p>
                    <ul style="padding-left: 18px; margin: 18px 0;">
                        %s
                    </ul>
                    %s
                    <hr style="border: none; border-top: 1px solid #e2e8f0; margin: 24px 0 16px;" />
                    <p style="font-size: 12px; color: #64748b; margin: 0;">
                        Bạn nhận được email này vì đã đăng ký theo dõi chuyên mục trên News AI.
                        <a href="%s" style="color: #dc2626; font-weight: 600;">Hủy đăng ký</a>
                    </p>
                </div>
                """.formatted(articles.size(), itemsHtml, extraNote, unsubscribeUrl);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject("[News AI] Có " + articles.size() + " bài viết mới trong chuyên mục bạn theo dõi");
            helper.setText(html, true);

            message.setHeader("List-Unsubscribe", "<" + unsubscribeUrl + ">");
            message.setHeader("List-Unsubscribe-Post", "List-Unsubscribe=One-Click");

            mailSender.send(message);
            log.info("Đã gửi email tổng hợp {} bài mới tới {}", articles.size(), toEmail);
        } catch (Exception e) {
            log.error("Lỗi gửi email tổng hợp tới {}: {}", toEmail, e.getMessage());
        }
    }
}