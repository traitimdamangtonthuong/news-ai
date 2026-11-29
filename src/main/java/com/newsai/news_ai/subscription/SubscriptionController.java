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
        return ResponseEntity.badRequest()
                .body("<h3>Thiếu mã xác nhận.</h3>");
    }
    try {
        subscriptionService.confirm(token.trim());
        return ResponseEntity.ok(
                "<h3>Xác nhận đăng ký thành công!</h3><p>Bạn sẽ nhận email khi chuyên mục có bài viết mới.</p>"
        );
    } catch (IllegalArgumentException e) {
        return ResponseEntity.badRequest()
                .body("<h3>Không thể xác nhận đăng ký</h3><p>" + e.getMessage() + "</p>");
    }
}

    @GetMapping(value = "/unsubscribe", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> unsubscribePage(@RequestParam("token") String token) {
        String categoryName = HtmlUtils.htmlEscape(subscriptionService.unsubscribe(token));
        String html = """
                <!doctype html>
                <html lang="vi">
                <head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
                <title>Đã hủy đăng ký - News AI</title></head>
                <body style="font-family: Arial, sans-serif; max-width: 480px; margin: 60px auto; padding: 24px; text-align: center; border: 1px solid #e2e8f0; border-radius: 10px;">
                    <h2 style="color: #334155;">Đã hủy nhận thông báo</h2>
                    <p>Địa chỉ email của bạn đã dừng nhận tin từ chuyên mục <strong>%s</strong>.</p>
                </body>
                </html>
                """.formatted(categoryName);
        return ResponseEntity.ok(html);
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
}