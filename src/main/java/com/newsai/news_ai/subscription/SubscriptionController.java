package com.newsai.news_ai.subscription;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;

@RestController
@RequestMapping("/api/subscriptions")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    public SubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    public record SubscribeRequest(String email, Long categoryId, Boolean consent) {}

    @PostMapping
    public ResponseEntity subscribe(@RequestBody SubscribeRequest request) {
        subscriptionService.requestSubscription(request.email(), request.categoryId(), request.consent());
        return ResponseEntity.accepted().body(Map.of(
                "message", "Nếu địa chỉ hợp lệ, email xác nhận đã được gửi. Vui lòng kiểm tra hộp thư."
        ));
    }

    @GetMapping(value = "/confirm", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> confirm(@RequestParam(name = "token", required = false) String token) {
        if (token == null || token.isBlank()) {
            return ResponseEntity.badRequest().body(renderHtml(
                    "Thiếu mã xác nhận",
                    "Liên kết xác nhận không hợp lệ do thiếu mã token.",
                    false
            ));
        }
        try {
            subscriptionService.confirmSubscription(token.trim());
            return ResponseEntity.ok(renderHtml(
                    "Xác nhận đăng ký thành công!",
                    "Bạn sẽ nhận được email tổng hợp mỗi khi chuyên mục có bài viết mới.",
                    true
            ));
        } catch (ResponseStatusException e) {
            String reason = e.getReason() != null ? e.getReason() : "Liên kết xác nhận không hợp lệ hoặc đã hết hạn.";
            return ResponseEntity.status(e.getStatusCode()).body(renderHtml(
                    "Không thể xác nhận đăng ký",
                    HtmlUtils.htmlEscape(reason),
                    false
            ));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(renderHtml(
                    "Không thể xác nhận đăng ký",
                    HtmlUtils.htmlEscape(e.getMessage() != null ? e.getMessage() : "Yêu cầu không hợp lệ."),
                    false
            ));
        }
    }

    @GetMapping(value = "/unsubscribe", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> unsubscribePage(@RequestParam(name = "token", required = false) String token) {
        if (token == null || token.isBlank()) {
            return ResponseEntity.badRequest().body(renderHtml(
                    "Thiếu mã hủy đăng ký",
                    "Liên kết hủy đăng ký không hợp lệ.",
                    false
            ));
        }
        try {
            String categoryName = HtmlUtils.htmlEscape(subscriptionService.unsubscribe(token.trim()));
            return ResponseEntity.ok(renderHtml(
                    "Đã hủy nhận thông báo",
                    "Địa chỉ email của bạn đã dừng nhận tin từ chuyên mục <strong>" + categoryName + "</strong>.",
                    true
            ));
        } catch (ResponseStatusException e) {
            String reason = e.getReason() != null ? e.getReason() : "Liên kết hủy đăng ký không hợp lệ.";
            return ResponseEntity.status(e.getStatusCode()).body(renderHtml(
                    "Không thể hủy đăng ký",
                    HtmlUtils.htmlEscape(reason),
                    false
            ));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(renderHtml(
                    "Không thể hủy đăng ký",
                    HtmlUtils.htmlEscape(e.getMessage() != null ? e.getMessage() : "Yêu cầu không hợp lệ."),
                    false
            ));
        }
    }

    @PostMapping(
        value = "/unsubscribe",
        consumes = {
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            MediaType.MULTIPART_FORM_DATA_VALUE
        }
    )
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void oneClickUnsubscribe(@RequestParam("token") String token) {
        subscriptionService.unsubscribe(token);
    }

    private String renderHtml(String title, String bodyHtml, boolean success) {
        String titleColor = success ? "#15803d" : "#b91c1c";
        return """
                <!doctype html>
                <html lang="vi">
                <head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
                <title>%s - News AI</title></head>
                <body style="font-family: Arial, sans-serif; max-width: 480px; margin: 60px auto; padding: 24px; text-align: center; border: 1px solid #e2e8f0; border-radius: 10px;">
                    <h2 style="color: %s;">%s</h2>
                    <p style="color: #334155; line-height: 1.5;">%s</p>
                </body>
                </html>
                """.formatted(HtmlUtils.htmlEscape(title), titleColor, HtmlUtils.htmlEscape(title), bodyHtml);
    }
}