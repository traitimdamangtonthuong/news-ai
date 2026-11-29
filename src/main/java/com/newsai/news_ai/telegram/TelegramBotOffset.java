package com.newsai.news_ai.telegram;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "telegram_bot_offset")
public class TelegramBotOffset {

    @Id
    private Short id = 1;

    @Column(name = "last_update_id", nullable = false)
    private Long lastUpdateId = 0L;

    public Short getId() { return id; }
    public void setId(Short id) { this.id = id; }
    public Long getLastUpdateId() { return lastUpdateId; }
    public void setLastUpdateId(Long lastUpdateId) { this.lastUpdateId = lastUpdateId; }
}