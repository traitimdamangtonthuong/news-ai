package com.newsai.news_ai.subscription;

import java.util.List;

public record ArticlesCrawledEvent(List<Long> articleIds) {}