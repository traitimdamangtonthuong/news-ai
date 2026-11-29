package com.newsai.news_ai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication	// Đây là application Spring Boot chính.
@EnableScheduling
@EnableAsync
public class NewsAiApplication {

	public static void main(String[] args) {
		SpringApplication.run(NewsAiApplication.class, args);
		/* start application
					↓
			scan các class
					↓
			tạo Spring beans
					↓
			cấu hình web server
					↓
			start embedded server */
	}

}
