package com.newsai.news_ai.crawler;

import java.util.List;

public record ArticlesCrawledEvent(List<Long> articleIds) {
}