package com.newsai.news_ai.telegram;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import com.newsai.news_ai.category.Category;
import com.newsai.news_ai.category.CategoryRepository;
import com.newsai.news_ai.telegram.TelegramApiClient.TelegramMessage;

@Service
public class TelegramCommandService {

    private final TelegramSubscriptionRepository subscriptionRepository;
    private final CategoryRepository categoryRepository;
    private final TelegramApiClient telegramApiClient;

    public TelegramCommandService(
            TelegramSubscriptionRepository subscriptionRepository,
            CategoryRepository categoryRepository,
            TelegramApiClient telegramApiClient) {
        this.subscriptionRepository = subscriptionRepository;
        this.categoryRepository = categoryRepository;
        this.telegramApiClient = telegramApiClient;
    }

    @Transactional
    public void handleIncomingMessage(TelegramMessage message) {
        if (message == null || message.chat() == null || message.text() == null) {
            return;
        }
        // Chỉ nhận tin nhắn trực tiếp từ người dùng cá nhân (bỏ qua group)
        if (!"private".equalsIgnoreCase(message.chat().type())) {
            return;
        }

        Long chatId = message.chat().id();
        String username = message.from() != null ? message.from().username() : null;
        String text = message.text().trim();

        if (text.startsWith("/start")) {
            handleStartCommand(chatId, username, text);
        } else if (text.equalsIgnoreCase("/list")) {
            handleListCommand(chatId);
        } else if (text.startsWith("/stop_")) {
            handleStopSingleCommand(chatId, text);
        } else if (text.equalsIgnoreCase("/stop")) {
            handleStopAllCommand(chatId);
        } else {
            sendHelp(chatId);
        }
    }

    private void handleStartCommand(Long chatId, String username, String text) {
        String[] parts = text.split("\\s+");
        if (parts.length < 2 || !parts[1].startsWith("cat_")) {
            sendHelp(chatId);
            return;
        }

        Long categoryId;
        try {
            categoryId = Long.parseLong(parts[1].substring(4));
        } catch (NumberFormatException e) {
            telegramApiClient.sendHtmlMessage(chatId, "Mã chuyên mục không hợp lệ. Vui lòng bấm lại nút từ website News AI.");
            return;
        }

        Optional<Category> categoryOpt = categoryRepository.findById(categoryId);
        if (categoryOpt.isEmpty()) {
            telegramApiClient.sendHtmlMessage(chatId, "Chuyên mục này không tồn tại hoặc đã bị xóa.");
            return;
        }

        Category category = categoryOpt.get();
        LocalDateTime now = LocalDateTime.now();

        TelegramSubscription sub = subscriptionRepository
                .findByChatIdAndCategoryId(chatId, categoryId)
                .orElseGet(() -> {
                    TelegramSubscription created = new TelegramSubscription();
                    created.setChatId(chatId);
                    created.setCategory(category);
                    created.setCreatedAt(now);
                    return created;
                });

        sub.setTelegramUsername(username);
        sub.setActive(true);
        sub.setUpdatedAt(now);
        subscriptionRepository.save(sub);

        String safeName = HtmlUtils.htmlEscape(category.getName());
        String reply = """
                ✅ <b>Đăng ký thành công!</b>
                Bạn sẽ nhận thông báo ngay khi chuyên mục <b>%s</b> có bài viết mới.

                • Xem danh sách theo dõi: /list
                • Hủy chuyên mục này: /stop_%d
                • Hủy tất cả thông báo: /stop
                """.formatted(safeName, category.getId());
        telegramApiClient.sendHtmlMessage(chatId, reply);
    }

    private void handleListCommand(Long chatId) {
        List<TelegramSubscription> activeSubs = subscriptionRepository.findActiveWithCategoryByChatId(chatId);
        if (activeSubs.isEmpty()) {
            telegramApiClient.sendHtmlMessage(
                    chatId,
                    "Bạn chưa theo dõi chuyên mục nào. Hãy chọn chuyên mục trên trang web <b>News AI</b> và bấm <i>Nhận tin qua Telegram</i>."
            );
            return;
        }

        StringBuilder sb = new StringBuilder("📌 <b>Các chuyên mục bạn đang theo dõi:</b>\n\n");
        for (TelegramSubscription sub : activeSubs) {
            Category c = sub.getCategory();
            sb.append("• <b>")
              .append(HtmlUtils.htmlEscape(c.getName()))
              .append("</b> — Hủy: /stop_")
              .append(c.getId())
              .append("\n");
        }
        sb.append("\nĐể dừng nhận toàn bộ tin: /stop");
        telegramApiClient.sendHtmlMessage(chatId, sb.toString());
    }

    private void handleStopSingleCommand(Long chatId, String text) {
        try {
            // Cắt bỏ hậu tố @BotUsername nếu người dùng bấm trên mobile
            String rawId = text.substring("/stop_".length()).split("@")[0];
            Long categoryId = Long.parseLong(rawId);
            int updated = subscriptionRepository.deactivateOne(chatId, categoryId, LocalDateTime.now());
            if (updated > 0) {
                telegramApiClient.sendHtmlMessage(chatId, "🔕 Đã hủy nhận thông báo cho chuyên mục #" + categoryId + ".");
            } else {
                telegramApiClient.sendHtmlMessage(chatId, "Bạn hiện không theo dõi chuyên mục này.");
            }
        } catch (NumberFormatException e) {
            telegramApiClient.sendHtmlMessage(chatId, "Lệnh không hợp lệ. Dùng /list để xem lệnh hủy tương ứng.");
        }
    }

    private void handleStopAllCommand(Long chatId) {
        int count = subscriptionRepository.deactivateAllByChatId(chatId, LocalDateTime.now());
        if (count > 0) {
            telegramApiClient.sendHtmlMessage(chatId, "🔕 Đã hủy toàn bộ " + count + " chuyên mục đang theo dõi.");
        } else {
            telegramApiClient.sendHtmlMessage(chatId, "Bạn chưa đăng ký theo dõi chuyên mục nào.");
        }
    }

    private void sendHelp(Long chatId) {
        String help = """
                👋 Chào mừng bạn đến với <b>News AI Bot</b>!

                Để nhận tin tức tự động:
                1. Truy cập website <b>News AI</b> và mở chuyên mục bạn quan tâm.
                2. Bấm nút <b>Nhận tin qua Telegram</b> rồi bấm <b>Start</b>.

                <b>Các lệnh hỗ trợ:</b>
                • /list — Xem chuyên mục đang theo dõi
                • /stop — Hủy nhận toàn bộ thông báo
                """;
        telegramApiClient.sendHtmlMessage(chatId, help);
    }

    @Transactional
    public void disableBlockedChat(Long chatId) {
        subscriptionRepository.deactivateAllByChatId(chatId, LocalDateTime.now());
    }
}