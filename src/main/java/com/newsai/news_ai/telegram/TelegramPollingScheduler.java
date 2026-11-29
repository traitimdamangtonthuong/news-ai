package com.newsai.news_ai.telegram;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.newsai.news_ai.telegram.TelegramApiClient.TelegramUpdate;

@Component
public class TelegramPollingScheduler {

    private final TelegramApiClient telegramApiClient;
    private final TelegramCommandService commandService;
    private final TelegramBotOffsetRepository offsetRepository;
    private final boolean enabled;

    public TelegramPollingScheduler(
            TelegramApiClient telegramApiClient,
            TelegramCommandService commandService,
            TelegramBotOffsetRepository offsetRepository,
            @Value("${telegram.bot.enabled:true}") boolean enabled) {
        this.telegramApiClient = telegramApiClient;
        this.commandService = commandService;
        this.offsetRepository = offsetRepository;
        this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "${telegram.bot.poll-delay-ms:3000}")
    public void pollUpdates() {
        if (!enabled || !telegramApiClient.isConfigured()) {
            return;
        }

        TelegramBotOffset state = offsetRepository.findById((short) 1)
                .orElseGet(() -> {
                    TelegramBotOffset init = new TelegramBotOffset();
                    init.setId((short) 1);
                    init.setLastUpdateId(0L);
                    return offsetRepository.save(init);
                });

        long nextOffset = state.getLastUpdateId() + 1;
        List<TelegramUpdate> updates = telegramApiClient.getUpdates(nextOffset);
        if (updates.isEmpty()) {
            return;
        }

        long maxUpdateId = state.getLastUpdateId();
        for (TelegramUpdate update : updates) {
            if (update.updateId() > maxUpdateId) {
                maxUpdateId = update.updateId();
            }
            commandService.handleIncomingMessage(update.message());
        }

        state.setLastUpdateId(maxUpdateId);
        offsetRepository.save(state);
    }
}