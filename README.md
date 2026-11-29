# News AI

**News AI** is an automated RSS news aggregation system with a context-aware AI assistant for article summarization and question answering.

> **Current status:** Backend, database, RSS crawler, article search/detail, and React News page are implemented. AI chatbot module runs on port 8081.

---

## Table of Contents

- [Project Overview](#project-overview)
- [Tech Stack](#tech-stack)
- [Directory Structure](#directory-structure)
- [Features](#features)
- [API Endpoints](#api-endpoints)
- [Setup Guide](#setup-guide)

---

## Project Overview

News AI collects articles from RSS/Atom feeds, stores them in PostgreSQL, and provides a REST API and React frontend. The AI chatbot answers questions using crawled articles as context with citations.

---

## Tech Stack

- **Backend**: Java 25, Spring Boot 4.1.1
- **Frontend**: React 19, TypeScript, Vite
- **Database**: PostgreSQL (port 5728)
- **AI Chatbot**: Standalone Java 21 service

---

## Directory Structure

```
news-ai/
├── pom.xml           # Backend Maven build
├── mvnw              # Backend Maven Wrapper
├── package.json      # Frontend dependencies
├── src/
│   ├── main/java/com/newsai/news_ai/   # Backend source
│   ├── ai-chatbot/               # Chatbot module
│   └── frontend/                 # React frontend
├── database/           # SQL migrations
└── design-note/      # Design documents
```

---

## Features

- RSS/Atom feed aggregation
- Article deduplication via canonical URLs
- Multi-level category hierarchy
- Paginated article search
- AI chatbot with extractive summarization
- React news reader with article detail view

---

## API Endpoints

- `GET /api/articles` — list articles
- `GET /api/articles/search` — search with filters
- `GET /api/articles/{id}` — article detail
- `POST /api/sources` — add RSS source
- `POST /api/crawl` — trigger crawler

---

## Setup Guide

1. Install JDK 25 and Node.js LTS
2. Start PostgreSQL, create `news_ai` database
3. Configure `DB_PASSWORD` environment variable
4. Run backend: `.\mvnw.cmd spring-boot:run`
5. Run frontend: `cd frontend && npm install && npm run dev`
6. Run chatbot: `cd ai-chatbot\ai-chatbot && .\mvnw.cmd package && java -jar target\ai-chatbot-0.1.0.jar`