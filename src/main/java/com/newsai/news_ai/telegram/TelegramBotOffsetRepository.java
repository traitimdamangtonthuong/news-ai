package com.newsai.news_ai.telegram;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TelegramBotOffsetRepository extends JpaRepository<TelegramBotOffset, Short> {
}