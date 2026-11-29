package com.newsai.news_ai.telegram;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@Component
public class TelegramApiClient {

    private static final Logger log = LoggerFactory.getLogger(TelegramApiClient.class);

    private final RestClient restClient;
    private final String botToken;

    public TelegramApiClient(@Value("${telegram.bot.token:}") String botToken) {
    this.botToken = botToken == null ? "" : botToken.trim();
    this.restClient = RestClient.builder()
            .baseUrl("https://api.telegram.org/bot" + this.botToken)
            .build();
}

    public boolean isConfigured() {
        return !botToken.isBlank();
    }

    public List<TelegramUpdate> getUpdates(long offset) {
        if (!isConfigured()) {
            return Collections.emptyList();
        }
        try {
            GetUpdatesResponse response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/getUpdates")
                            .queryParam("offset", offset)
                            .queryParam("limit", 100)
                            .queryParam("timeout", 25)
                            .build())
                    .retrieve()
                    .body(GetUpdatesResponse.class);

            if (response != null && response.ok() && response.result() != null) {
                return response.result();
            }
        } catch (Exception e) {
            log.warn("Lỗi gọi Telegram getUpdates: {}", e.getMessage());
        }
        return Collections.emptyList();
    }

    public void sendHtmlMessage(Long chatId, String htmlText) {
        if (!isConfigured()) {
            return;
        }
        try {
            restClient.post()
                    .uri("/sendMessage")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "chat_id", chatId,
                            "text", htmlText,
                            "parse_mode", "HTML",
                            "disable_web_page_preview", false
                    ))
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.Forbidden e) {
            throw new BotBlockedException(chatId);
        } catch (Exception e) {
            log.warn("Không gửi được tin nhắn Telegram tới chatId={}: {}", chatId, e.getMessage());
        }
    }

    public static class BotBlockedException extends RuntimeException {
        private final Long chatId;
        public BotBlockedException(Long chatId) {
            super("Bot blocked by chatId=" + chatId);
            this.chatId = chatId;
        }
        public Long getChatId() { return chatId; }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record GetUpdatesResponse(boolean ok, List<TelegramUpdate> result) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TelegramUpdate(
            @JsonProperty("update_id") long updateId,
            TelegramMessage message
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TelegramMessage(
            @JsonProperty("message_id") long messageId,
            TelegramChat chat,
            TelegramUser from,
            String text
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TelegramChat(long id, String type) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TelegramUser(long id, String username, @JsonProperty("first_name") String firstName) {}
}