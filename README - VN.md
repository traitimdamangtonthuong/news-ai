# News AI

**News AI** là hệ thống tổng hợp tin tức tự động qua RSS/Atom tích hợp trợ lý AI nhận biết ngữ cảnh để tóm tắt bài báo và trả lời câu hỏi. Hệ thống tự động thu thập bài viết từ các nguồn RSS/Atom bên ngoài, khử trùng lặp và làm giàu nội dung, lưu trữ vào cơ sở dữ liệu PostgreSQL, cung cấp dữ liệu qua Spring Boot REST API, đồng thời đi kèm giao diện người dùng React và một dịch vụ AI Chatbot viết bằng Java độc lập giúp giải đáp thắc mắc dựa trên kho bài báo đã thu thập — kèm theo trích dẫn liên kết trực tiếp về bài báo gốc.

> **Trạng thái hiện tại:** Các thành phần Backend, cơ sở dữ liệu, trình thu thập dữ liệu RSS (crawler), tính năng tìm kiếm/xem chi tiết bài báo và trang tin tức React đã được triển khai hoàn chỉnh. Module AI Chatbot độc lập chạy trên cổng `8081` và đã được tích hợp vào giao diện dưới dạng widget chat tương tác. Các tính năng AI chuyên sâu hơn như vector embeddings hay RAG đầy đủ nằm trong định hướng phát triển tiếp theo.

---

## Mục lục

- [Tổng quan dự án &amp; Kiến trúc hệ thống](#tổng-quan-dự-án--kiến-trúc-hệ-thống)
- [Công nghệ sử dụng (Tech Stack)](#công-nghệ-sử-dụng-tech-stack)
- [Cấu trúc thư mục &amp; Giải thích chi tiết từng file](#cấu-trúc-thư-mục--giải-thích-chi-tiết-từng-file)
- [Các tính năng hiện có (Phân tích chi tiết luồng hoạt động)](#các-tính-năng-hiện-có-phân-tích-chi-tiết-luồng-hoạt-động)
- [Danh sách API Endpoints](#danh-sách-api-endpoints)
- [Hướng dẫn cài đặt &amp; Khởi chạy (Local Setup &amp; Installation Guide)](#hướng-dẫn-cài-đặt--khởi-chạy-local-setup--installation-guide)

---

## Tổng quan dự án & Kiến trúc hệ thống

### Mục tiêu dự án

**News AI** tổng hợp tin tức từ nhiều nguồn báo chí uy tín thông qua các luồng RSS/Atom, chuẩn hóa và loại bỏ dữ liệu trùng lặp, phân loại bài báo vào hệ thống cây chuyên mục đa cấp và cung cấp toàn bộ dữ liệu thông qua REST API. Dịch vụ AI Chatbot độc lập cho phép người dùng đặt câu hỏi bằng ngôn ngữ tự nhiên về các bài báo đã thu thập; hệ thống sẽ truy xuất các bài viết liên quan, tóm tắt nội dung (mặc định sử dụng thuật toán tóm tắt trích xuất ngoại tuyến — *extractive*, tùy chọn tích hợp mô hình ngôn ngữ lớn *Google Gemini LLM* kèm cơ chế dự phòng) và trả về câu trả lời kèm trích dẫn nguồn rõ ràng.

### Luồng giao tiếp & Cổng kết nối

| Thành phần                 | Công nghệ                           | Cổng (Port) | Vai trò                                                                                              |
| :--------------------------- | :------------------------------------ | :----------: | :---------------------------------------------------------------------------------------------------- |
| **Frontend**           | React + TypeScript + Vite             |   `5173`   | Hiển thị bảng tin, thanh điều hướng chuyên mục, trang chi tiết bài báo và widget chat AI |
| **Core Backend**       | Spring Boot REST API (Java)           |   `8080`   | Xử lý CRUD cho bài viết/nguồn báo/chuyên mục, điều phối cào RSS, tìm kiếm phân trang   |
| **AI Chatbot Service** | Java độc lập (không dùng Spring) |   `8081`   | Phân tích câu hỏi, truy xuất bài viết, tóm tắt nội dung và tích hợp Gemini API           |
| **Database**           | PostgreSQL                            |   `5728`   | Lưu trữ bền vững các bảng `articles`, `sources`, `categories`                             |
| **External Sources**   | RSS/Atom feeds, trang web báo chí   |      —      | Nguồn cung cấp tin tức thông qua bộ phân tích ROME và bộ cào HTML Jsoup                     |

### Sơ đồ kiến trúc hệ thống (Mermaid)

```mermaid
flowchart TD
    %% External users and clients
    User((User / Reader))
    Postman((Postman / API Client))

    %% Frontend
    subgraph Frontend ["Frontend — React + TypeScript + Vite — Port 5173"]
        FW["News Page & Search"]
        AD["Article Detail"]
        CW["Chatbot Widget / Chat Page"]
    end

    %% Core Backend
    subgraph Backend ["Core Backend — Spring Boot REST API — Port 8080"]
        AC[ArticleController]
        CC[CategoryController]
        SC[SourceController]
        CRC[CrawlController]
        AS[ArticleService]
        CS[CategoryService]
        SS[SourceService]
        RCS[RssCrawlerService]
        AR[ArticleRepository]
        CR[CategoryRepository]
        SR[SourceRepository]
    end

    %% AI Chatbot
    subgraph Chatbot ["AI Chatbot Service — Port 8081"]
        CHS["ChatHttpServer :8081"]
        NCS[NewsChatbotService]
        QA[QueryAnalyzer]
        RS[RelevanceScorer]
        SUM["ArticleSummarizer — Extractive / Gemini"]
    end

    %% Database and external
    subgraph Data ["Data Layer"]
        DB[("PostgreSQL :5728<br/>articles / sources / categories")]
    end

    subgraph External ["External Sources"]
        RSS["RSS / Atom Feeds<br/>VnExpress, Thanh Niên, Nhân Dân..."]
        WEB["Article HTML Pages<br/>Jsoup scraping + breadcrumb extraction"]
    end

    %% LLM
    subgraph LLM ["External AI"]
        GEM["Google Gemini API<br/>generativelanguage.googleapis.com"]
    end

    %% Connections — Frontend to Backend
    User -->|"HTTP / UI"| FW
    User -->|"HTTP / UI"| AD
    User -->|"HTTP / UI"| CW

    FW -->|"GET /api/* via Vite proxy"| AC
    AD -->|"GET /api/articles/{id}"| AC
    CW -->|"POST /chatbot-api/chat via Vite proxy"| CHS

    %% Connections — Backend internal
    AC --> AS
    CC --> CS
    SC --> SS
    CRC --> RCS

    AS --> AR
    CS --> CR
    SS --> SR
    RCS --> AR
    RCS --> CR
    RCS --> SR

    %% Connections — Backend to data and external
    AR --> DB
    CR --> DB
    SR --> DB

    RCS -->|"fetch feed"| RSS
    RCS -->|"scrape article page"| WEB

    %% Connections — AI Chatbot
    CHS --> NCS
    NCS --> QA
    NCS --> RS
    NCS --> SUM
    NCS -->|"GET /api/articles/search, /api/articles/{id}, /api/sources, /api/categories"| AC
    SUM -->|"REST, retry + multi-model fallback"| GEM

    %% Styling
    classDef frontend fill:#e1f5fe,stroke:#01579b,stroke-width:2px;
    classDef backend fill:#fff3e0,stroke:#e65100,stroke-width:2px;
    classDef chatbot fill:#f3e5f5,stroke:#4a148c,stroke-width:2px;
    classDef data fill:#e8f5e9,stroke:#1b5e20,stroke-width:2px;
    classDef external fill:#fce4ec,stroke:#880e4f,stroke-width:2px;
    classDef llm fill:#ffebee,stroke:#b71c1c,stroke-width:2px;

    class FW,AD,CW frontend;
    class AC,CC,SC,CRC,AS,CS,SS,RCS,AR,CR,SR backend;
    class CHS,NCS,QA,RS,SUM chatbot;
    class DB data;
    class RSS,WEB external;
    class GEM llm;
```

### Tóm tắt luồng dữ liệu

1. Nguồn báo (ví dụ: VnExpress) được đăng ký thông qua `POST /api/sources` kèm theo đường dẫn `rssUrl`.
2. Gọi `POST /api/crawl` (hoặc `POST /api/crawl/sources/{id}`) để kích hoạt `RssCrawlerService`. Service này tải feed bằng `RssFeedFetcher`, phân tích cú pháp XML bằng thư viện ROME thông qua `FeedItemMapper`, chuẩn hóa đường dẫn bằng `ArticleUrlNormalizer` và lưu/cập nhật bài viết qua `ArticleService.upsertFromCrawl` (định danh bằng `canonicalUrl`, phân loại trạng thái `CREATED` / `UPDATED` / `UNCHANGED`).
3. Đối với các bài báo mới hoàn toàn, `ArticlePageScraper` sẽ tải trang HTML gốc, bóc tách thanh điều hướng (*breadcrumb*), xây dựng cây chuyên mục N cấp, loại bỏ mã rác/quảng cáo và lưu nội dung chi tiết đầy đủ.
4. Người dùng duyệt và tìm kiếm tin tức trên Frontend; giao diện gọi `GET /api/articles/search` với các bộ lọc tùy chọn theo từ khóa, nguồn báo, chuyên mục, khoảng thời gian và phân trang.
5. Người dùng đặt câu hỏi cho AI Chatbot; `NewsChatbotService` phân tích truy vấn, tìm kiếm các bài báo liên quan qua REST API của Backend, chấm điểm mức độ liên quan, tóm tắt nội dung (theo phương pháp trích xuất *extractive* hoặc qua *Gemini API*) và trả về câu trả lời kèm danh sách trích dẫn đánh số thứ tự.

---

## Công nghệ sử dụng (Tech Stack)

Các phiên bản dưới đây được trích xuất trực tiếp từ `pom.xml`, `ai-chatbot/ai-chatbot/pom.xml` và `frontend/package.json`:

| Thành phần                               | Công nghệ / Thư viện            | Phiên bản | Vai trò trong dự án                                                                |
| :----------------------------------------- | :---------------------------------- | :---------: | :------------------------------------------------------------------------------------ |
| **Ngôn ngữ Core Backend**          | Java                                |   `25`   | Xử lý nghiệp vụ backend, entities, services, controllers, crawler                 |
| **Build / Quản lý thư viện**     | Maven (Spring Boot Starter Parent)  |  `4.1.1`  | Đóng gói, quản lý dependencies và nhúng web server                             |
| **Web Framework**                    | Spring Boot WebMVC                  |  `4.1.1`  | Xây dựng REST controllers, chạy máy chủ nhúng Tomcat                            |
| **Tầng lưu trữ (Persistence)**    | Spring Data JPA + Hibernate         |  `4.1.1`  | Ánh xạ đối tượng JPA, repositories, truy vấn PostgreSQL                        |
| **Kiểm tra dữ liệu (Validation)** | Spring Boot Validation              |  `4.1.1`  | Ràng buộc dữ liệu đầu vào (`@Valid`, `@NotBlank`, `@Size`)               |
| **Phân tích RSS/Atom**             | ROME                                |  `2.1.0`  | Đọc và phân tích cú pháp các luồng RSS 2.0 và Atom                          |
| **Cào dữ liệu HTML**              | Jsoup                               | `1.17.2` | Bóc tách nội dung bài báo, trích xuất breadcrumb và lọc rác HTML            |
| **JDBC Driver**                      | PostgreSQL                          | `runtime` | Kết nối cơ sở dữ liệu PostgreSQL                                                |
| **Ngôn ngữ AI Chatbot**            | Java                                |   `21`   | Dịch vụ chatbot chạy độc lập (không sử dụng Spring Boot)                     |
| **Xử lý JSON (Chatbot)**           | Jackson (`databind` + `jsr310`) | `2.17.2` | Tuần tự hóa / giải tuần tự hóa JSON cho REST client và server                 |
| **HTTP Client (Chatbot)**            | JDK `java.net.http`               | `JDK 21` | Gọi REST API tới Backend và Google Gemini API                                      |
| **Embedded HTTP Server**             | `com.sun.net.httpserver`          | `JDK 21` | Máy chủ HTTP gọn nhẹ phục vụ chatbot trên cổng `8081`                       |
| **Ngôn ngữ Frontend**              | TypeScript                          | `~6.0.2` | Phát triển mã nguồn giao diện người dùng có kiểm soát kiểu dữ liệu      |
| **Frontend Framework**               | React                               | `19.2.8` | Xây dựng các thành phần giao diện (components) và trang (pages)                |
| **Thư viện Render**                | React DOM                           | `19.2.8` | Kết xuất cây giao diện lên DOM của trình duyệt                                |
| **Build Tool & Dev Server**          | Vite                                |  `8.3.0`  | Chạy môi trường dev, đóng gói bundle và cấu hình proxy tới Backend/Chatbot |
| **Định tuyến (Routing)**          | React Router DOM                    | `7.18.6` | Điều hướng trang phía client (SPA routing)                                       |
| **HTTP Client (Frontend)**           | Axios                               | `1.21.1` | Gọi API từ giao diện tới Backend                                                  |
| **Bộ biểu tượng (Icons)**        | Lucide React                        | `1.79.0` | Cung cấp hệ thống icon cho giao diện                                              |
| **Cơ sở dữ liệu**                | PostgreSQL                          |     —     | Lưu trữ dữ liệu bền vững (cấu hình tại cổng `5728`)                       |
| **Dịch vụ AI bên ngoài**         | Google Gemini API                   |     —     | Tùy chọn tóm tắt bằng LLM kèm cơ chế retry và fallback đa model             |

---

## Cấu trúc thư mục & Giải thích chi tiết từng file

### Cây thư mục toàn bộ dự án

*(Đã loại bỏ các thư mục sinh tự động như `node_modules`, `target`, và `.git`)*

```text
news-ai/
├── pom.xml                                      # Cấu hình Maven cho Backend (Spring Boot 4.1.1, Java 25)
├── mvnw / mvnw.cmd                              # Maven Wrapper cho Backend
├── package.json / package-lock.json             # Khai báo dependencies cấp thư mục gốc
├── src/
│   ├── main/
│   │   ├── java/com/newsai/news_ai/
│   │   │   ├── NewsAiApplication.java
│   │   │   ├── article/
│   │   │   │   ├── Article.java
│   │   │   │   ├── ArticleController.java
│   │   │   │   ├── ArticleService.java
│   │   │   │   ├── ArticleRepository.java
│   │   │   │   ├── ArticleSearchItem.java
│   │   │   │   ├── ArticleSearchResponse.java
│   │   │   │   ├── ArticleCrawlOutcome.java
│   │   │   │   ├── ArticleCrawlStatus.java
│   │   │   │   └── CategorySource.java
│   │   │   ├── category/
│   │   │   │   ├── Category.java
│   │   │   │   ├── CategoryController.java
│   │   │   │   ├── CategoryService.java
│   │   │   │   └── CategoryRepository.java
│   │   │   ├── source/
│   │   │   │   ├── Source.java
│   │   │   │   ├── SourceController.java
│   │   │   │   ├── SourceService.java
│   │   │   │   └── SourceRepository.java
│   │   │   ├── crawler/
│   │   │   │   ├── RssCrawlerService.java
│   │   │   │   ├── RssFeedFetcher.java
│   │   │   │   ├── FeedItemMapper.java
│   │   │   │   ├── FeedParseResult.java
│   │   │   │   ├── RssFeedItem.java
│   │   │   │   ├── RssCategoryResolver.java
│   │   │   │   ├── ArticlePageScraper.java
│   │   │   │   ├── ArticleScrapeResult.java
│   │   │   │   ├── BreadcrumbResult.java
│   │   │   │   ├── CrawlController.java
│   │   │   │   ├── CrawlerConfig.java
│   │   │   │   ├── CrawlerProperties.java
│   │   │   │   ├── CrawlResult.java
│   │   │   │   ├── CrawlScheduler.java
│   │   │   │   ├── RssCrawlException.java
│   │   │   │   └── ArticleUrlNormalizer.java
│   │   │   └── error/
│   │   │       ├── ApiError.java
│   │   │       ├── GlobalExceptionHandler.java
│   │   │       └── ResourceNotFoundException.java
│   │   └── resources/
│   │       ├── application.properties
│   │       └── fixtures/
│   │           ├── feed-vnexpress.xml
│   │           ├── feed-nhandan.xml
│   │           └── feed-thanhnien.xml
│   └── test/
│       └── java/com/newsai/news_ai/
│           ├── NewsAiApplicationTests.java
│           ├── article/
│           │   ├── ArticleServiceCrawlUpsertTest.java
│           │   └── ArticleServiceSearchTest.java
│           └── crawler/
│               ├── ArticlePageScraperTest.java
│               ├── ArticleUrlNormalizerTest.java
│               ├── CrawlControllerTest.java
│               ├── CrawlerEndToEndTest.java
│               ├── FeedItemMapperTest.java
│               ├── FixtureProbeTest.java
│               ├── RssCategoryResolverTest.java
│               └── RssCrawlerServiceTest.java
├── ai-chatbot/
│   └── ai-chatbot/
│       ├── pom.xml                              # Cấu hình Maven độc lập cho Chatbot (Java 21, Jackson 2.17.2)
│       ├── mvnw / mvnw.cmd                      # Maven Wrapper cho module AI Chatbot
│       ├── README.md                            # Tài liệu hướng dẫn riêng của module Chatbot
│       ├── src/main/java/com/newsai/aichatbot/
│       │   ├── Main.java
│       │   ├── config/ChatbotConfig.java
│       │   ├── client/
│       │   │   ├── NewsApi.java
│       │   │   ├── NewsApiClient.java
│       │   │   ├── NewsApiException.java
│       │   │   ├── SearchRequest.java
│       │   │   └── dto/
│       │   │       ├── ArticleDetailDto.java
│       │   │       ├── ArticleSearchItemDto.java
│       │   │       ├── ArticleSearchResponseDto.java
│       │   │       └── NamedItemDto.java
│       │   ├── model/
│       │   │   ├── ArticleContext.java
│       │   │   ├── ChatAnswer.java
│       │   │   ├── Citation.java
│       │   │   └── SearchPlan.java
│       │   ├── service/
│       │   │   ├── NewsChatbotService.java
│       │   │   ├── QueryAnalyzer.java
│       │   │   ├── RelevanceScorer.java
│       │   │   ├── ArticleSummarizer.java
│       │   │   ├── ExtractiveArticleSummarizer.java
│       │   │   └── LlmArticleSummarizer.java
│       │   ├── text/
│       │   │   ├── HtmlCleaner.java
│       │   │   └── TextUtils.java
│       │   └── web/
│       │       ├── ChatHttpServer.java
│       │       └── ChatRequestDto.java
│       └── src/main/resources/static/index.html # Giao diện web độc lập của AI Chatbot
├── frontend/
│   ├── package.json / package-lock.json
│   ├── vite.config.ts                           # Cấu hình Vite + proxy API (:8080, :8081)
│   ├── tailwind.config.js
│   ├── postcss.config.js
│   ├── tsconfig.json / tsconfig.app.json / tsconfig.node.json
│   ├── .oxlintrc.json
│   ├── index.html
│   ├── public/
│   │   ├── chatbot-popup-demo.html
│   │   ├── favicon.svg
│   │   └── icons.svg
│   └── src/
│       ├── main.tsx
│       ├── App.tsx
│       ├── index.css / App.css
│       ├── assets/{hero.png,react.svg,vite.svg}
│       ├── api/
│       │   ├── client.ts
│       │   ├── articles.ts
│       │   └── chatbot.ts
│       ├── types/
│       │   ├── articles.ts
│       │   ├── chatbot.ts
│       │   └── index.ts
│       ├── lib/articleFormat.ts
│       ├── components/{Layout.tsx,Navbar.tsx,ChatbotWidget.tsx}
│       └── pages/{NewsPage.tsx,ArticleDetail.tsx,ArticleDetailPage.tsx,
│                ChatPage.tsx,Home.tsx,Search.tsx}
├── database/
│   ├── data/                                    # Các file SQL dữ liệu mẫu
│   └── manual-migrations/
│       └── 001-articles-content-bytea-to-text.sql
├── design-note/
│   ├── overview.md
│   ├── overview-current.md
│   └── overview-demo.md
├── postman/
│   ├── collections/                             # Bộ sưu tập Postman test API News AI
│   ├── environments/News AI Local.environment.yaml
│   └── globals/workspace.globals.yaml
├── .github/CODEOWNERS
├── .gitignore
├── .gitattributes
├── .vscode/settings.json
└── README.md
```

---

### Chi tiết các file mã nguồn Backend (`src/main/java/com/newsai/news_ai/`)

#### `NewsAiApplication.java` — `src/main/java/com/newsai/news_ai/NewsAiApplication.java`

Điểm khởi chạy chính của ứng dụng Spring Boot. Được đánh dấu `@SpringBootApplication`, hàm `main` gọi `SpringApplication.run()` để khởi động máy chủ web nhúng, quét classpath và khởi tạo các Spring bean. Đặt tại package gốc `com.newsai.news_ai` để bao phủ toàn bộ các package con (`article`, `category`, `source`, `crawler`, `error`).

---

#### Package `article` — Quản lý Bài viết

* **`Article.java`** — Entity JPA ánh xạ tới bảng `articles` trong PostgreSQL, đại diện cho một bài báo được cào tự động hoặc tạo thủ công.

  * **Các trường chính:**
    * `id`: Khóa chính tự tăng (`@Id @GeneratedValue(IDENTITY)`).
    * `title`: Tiêu đề bài báo (`@NotBlank`, `@Size(max=500)`, `VARCHAR(500)`).
    * `description` / `content`: Tóm tắt và nội dung chi tiết bài viết (`@Column(columnDefinition="TEXT")`).
    * `source`: Quan hệ `@ManyToOne` tới `Source` qua cột `source_id` (bắt buộc).
    * `category`: Quan hệ `@ManyToOne` tới `Category` qua cột `category_id` (tùy chọn).
    * `url`: Đường dẫn gốc từ tòa soạn (`@NotBlank`, `@Size(max=2048)`, `UNIQUE`), không bao giờ bị ghi đè bởi URL chuẩn hóa.
    * `imageUrl`: Đường dẫn ảnh đại diện (`VARCHAR(2048)`).
    * `publishedAt`, `crawledAt`, `lastCrawledAt`, `updatedAt`: Các mốc thời gian kiểu `LocalDateTime`.
    * `canonicalUrl`: Đường dẫn đã chuẩn hóa (`VARCHAR(2048)`, ràng buộc duy nhất `uk_articles_canonical_url`), giúp crawler định danh bài báo ổn định qua các lần chạy lại (các bản ghi cũ có thể mang giá trị `NULL`).
    * `categorySource`: Enum `@Enumerated(STRING)` (`MANUAL` / `CRAWLER` / `null`) xác định nguồn gốc gán chuyên mục.
  * **Liên kết:** Lưu trữ qua `ArticleRepository`; được xử lý trong `ArticleService` và cung cấp dữ liệu cho AI Chatbot thông qua `GET /api/articles/{id}`.
* **`ArticleController.java`** — `@RestController` ánh xạ tại `/api/articles`, cung cấp các REST endpoint thao tác với bài viết (lấy danh sách, tìm kiếm phân trang `/search`, lấy theo ID, lọc theo nguồn/chuyên mục, tìm theo URL gốc, thêm/sửa/xóa bài viết). Toàn bộ logic nghiệp vụ được ủy quyền cho `ArticleService`; các request ghi dữ liệu dùng `@Valid` để tự động trả về lỗi HTTP `400` thông qua `GlobalExceptionHandler` nếu vi phạm ràng buộc.
* **`ArticleService.java`** — `@Service` chứa toàn bộ logic xử lý bài viết, tiêm phụ thuộc `ArticleRepository`, `SourceRepository` và `CategoryRepository`.

  * **Các phương thức trọng tâm:**
    * `getAllArticles()`, `getArticleById(id)` (ném `ResourceNotFoundException` — HTTP 404 nếu không tồn tại), `getArticlesBySourceId(sourceId)`, `getArticlesByCategoryId(categoryId)`, `getArticleByUrl(url)`, `existsByCanonicalUrl(canonicalUrl)`, `deleteArticle(id)`.
    * `addArticle(article)`: Chạy trong `@Transactional`, đặt `id=null`, gán `crawledAt=now`, ánh xạ `source`/`category` theo ID và đánh dấu `CategorySource.MANUAL` nếu có truyền chuyên mục.
    * `upsertFromCrawl(candidate)`: Cơ chế tạo mới hoặc làm mới bài viết dành cho crawler. Định danh bài viết dựa trên `canonicalUrl` (tính qua `ArticleUrlNormalizer.normalize`), đồng thời hỗ trợ đối chiếu ngược bằng `url` gốc và bổ sung `canonicalUrl` cho các bản ghi cũ. So sánh sự thay đổi của các trường `title`, `description`, `content`, `imageUrl`, `publishedAt` và `category` (chỉ cập nhật chuyên mục nếu không phải `MANUAL`). Mốc `lastCrawledAt` luôn cập nhật mỗi lần quét, còn `updatedAt` chỉ cập nhật khi dữ liệu thực sự thay đổi. Trả về `ArticleCrawlOutcome(status, article)` với trạng thái `CREATED`, `UPDATED` hoặc `UNCHANGED`.
    * `searchArticles(...)`: Xây dựng truy vấn động bằng JPA `Specification` (tìm kiếm không phân biệt hoa thường trên `title`, `description`, `content` có escape ký tự đặc biệt `LIKE`; lọc theo `sourceId`, `categoryId` và khoảng thời gian `publishedFrom`–`publishedTo`). Kiểm tra hợp lệ `page >= 0` và `1 <= size <= 50`, sắp xếp theo `publishedAt DESC, id DESC`, trả về `ArticleSearchResponse` chứa danh sách DTO gọn nhẹ `ArticleSearchItem` (không kèm `content` đầy đủ). Đặc biệt, hàm gọi `collectDescendantCategoryIds` sử dụng thuật toán duyệt theo chiều rộng (**BFS**) để gom toàn bộ ID chuyên mục con/cháu của `categoryId` truyền vào và lọc bằng mệnh đề `IN`.
* **`ArticleRepository.java`** — Interface kế thừa `JpaRepository<Article, Long>` và `JpaSpecificationExecutor<Article>`. Khai báo các truy vấn tùy chỉnh `findBySourceId`, `findByCategoryId`, `findByUrl`, `findByCanonicalUrl`, `existsByCanonicalUrl` và hỗ trợ truy vấn phân trang động `findAll(Specification, Pageable)`.
* **`ArticleSearchItem.java`** — Java `record` làm DTO cho kết quả tìm kiếm, gồm `id`, `title`, `description`, `imageUrl`, `publishedAt`, `source` (`Reference{id, name}`), `category` (`Reference{id, name}` hoặc `null`). Lược bỏ trường `content` để giảm dung lượng payload khi tải danh sách.
* **`ArticleSearchResponse.java`** — Java `record` đóng gói trang kết quả tìm kiếm: `items` (`List<ArticleSearchItem>`), `page`, `size`, `totalElements`, `totalPages`.
* **`ArticleCrawlOutcome.java`** — Java `record` kết quả trả về từ `ArticleService.upsertFromCrawl`, gồm `status` (`ArticleCrawlStatus`) và thực thể `article` đã lưu.
* **`ArticleCrawlStatus.java`** — Enum biểu diễn trạng thái xử lý của từng bài khi cào: `CREATED` (tạo mới), `UPDATED` (cập nhật do có thay đổi), `UNCHANGED` (không có thay đổi mới).
* **`CategorySource.java`** — Enum phân định quyền sở hữu chuyên mục của bài viết: `MANUAL` (người dùng/quản trị viên gán thủ công, crawler không được phép ghi đè) và `CRAWLER` (crawler tự động gán từ feed/breadcrumb, có thể cập nhật ở các lần chạy sau).

---

#### Package `category` — Quản lý Chuyên mục

* **`Category.java`** — Entity JPA ánh xạ tới bảng `categories`. Gồm các trường: `id`, `name` (`@NotBlank`, `@Size(max=100)`, unique), `slug` (định danh URL dùng để khớp breadcrumb), và `parent` (`@ManyToOne(fetch=LAZY)` tự tham chiếu chính bảng `categories` để tạo cấu trúc cây chuyên mục đa cấp).
* **`CategoryController.java`** — `@RestController` ánh xạ tại `/api/categories`, cung cấp đầy đủ các API CRUD (`GET`, `POST`, `PUT`, `DELETE`) và ủy quyền xử lý cho `CategoryService`.
* **`CategoryService.java`** — `@Service` xử lý nghiệp vụ chuyên mục: `getAllCategories()`, `getCategoryById(id)`, `addCategory(category)`, `updateCategory(id, updatedCategory)` (`@Transactional`, cập nhật tên chuyên mục), và `deleteCategory(id)`.
* **`CategoryRepository.java`** — Kế thừa `JpaRepository<Category, Long>`, bổ sung các phương thức tìm kiếm `findByName`, `findBySlug`, `findByNameAndParent` và `findBySlugAndParent` giúp crawler phân biệt chính xác các chuyên mục trùng tên nhưng khác chuyên mục cha.

---

#### Package `source` — Quản lý Nguồn báo

* **`Source.java`** — Entity JPA ánh xạ tới bảng `sources`. Gồm: `id`, `name` (`@NotBlank`, `@Size(max=100)`, unique), `baseUrl` (`@NotBlank`, `@Size(max=2048)`, unique), và `rssUrl` (`@Size(max=2048)`, đường dẫn RSS feed tùy chọn).
* **`SourceController.java`** — `@RestController` ánh xạ tại `/api/sources`, cung cấp các endpoint CRUD cho nguồn báo.
* **`SourceService.java`** — `@Service` thực hiện các thao tác CRUD chuẩn trên `SourceRepository` kèm kiểm tra tồn tại và ném lỗi `404` khi thiếu bản ghi.
* **`SourceRepository.java`** — Interface kế thừa `JpaRepository<Source, Long>`.

---

#### Package `crawler` — Thu thập & Bóc tách Dữ liệu Tin tức

* **`RssCrawlerService.java`** — `@Service` điều phối toàn bộ quy trình cào dữ liệu: tải feed → phân tích → lưu từng bài viết. Không bọc toàn bộ phiên cào trong một transaction lớn mà tách transaction cho từng bài báo thông qua `ArticleService.upsertFromCrawl` để tránh việc một bài lỗi làm rollback cả phiên.

  * `crawlAll()`: Quét qua tất cả các `Source` có cấu hình `rssUrl` và trả về `List<CrawlResult>`.
  * `crawlSource(sourceId)` / `crawlSource(Source)`: Tải feed qua `RssFeedFetcher`, parse bằng `FeedItemMapper`, giới hạn số bài tối đa theo `maxItemsPerFeed` (`200`), lọc trùng trong nội bộ phiên chạy bằng `HashSet` các `canonicalUrl`, sau đó gọi `upsertItem` cho từng mục.
  * `upsertItem(...)`: Chuyển đổi `RssFeedItem` thành `Article`, gọi `ArticleService.upsertFromCrawl`, xử lý tranh chấp ghi đồng thời (`DataIntegrityViolationException`) bằng cơ chế thử lại một lần.
  * `toArticle(item, source)`: Xác định chuyên mục dự phòng từ thẻ `<category>` trong XML hoặc qua `RssCategoryResolver`. Nếu là bài báo **mới** (chưa tồn tại trong DB theo `canonicalUrl`), gọi `ArticlePageScraper` để cào nội dung HTML chi tiết, kiểm tra chất lượng nội dung (yêu cầu tối thiểu 2 thẻ `<p>` và lọc bỏ bài phỏng vấn/hỏi đáp dày đặc), bóc tách chuỗi breadcrumb và gọi `findOrCreateCategory` để tự động dựng cây chuyên mục đa cấp.
  * `findOrCreateCategory(name, slug, parent)`: Tìm hoặc tạo mới chuyên mục theo ngữ cảnh chuyên mục cha một cách an toàn đa luồng (bắt `DataIntegrityViolationException` nếu luồng khác vừa tạo đồng thời).
* **`RssFeedFetcher.java`** — `@Component` sử dụng `RestClient` bọc trên JDK `HttpClient` để tải luồng dữ liệu `InputStream` từ `rssUrl`. Tự động theo dõi chuyển hướng (redirects), áp dụng timeout kết nối/đọc và `User-Agent` từ `CrawlerProperties`, chấp nhận các định dạng `application/rss+xml`, `application/atom+xml`, `application/xml`. Ném `RssCrawlException` khi gặp lỗi HTTP hoặc lỗi mạng.
* **`FeedItemMapper.java`** — `@Component` sử dụng thư viện ROME (`SyndFeedInput`, `XmlReader`) để phân tích RSS 2.0 và Atom feed. Chuyển đổi từng `SyndEntry` thành `RssFeedItem` (làm sạch tiêu đề, chuẩn hóa link tương đối thành tuyệt đối theo `baseUrl` của nguồn, lọc thẻ HTML trong tóm tắt, lấy nội dung từ `content:encoded`, trích xuất ảnh từ thẻ `<enclosure>`, quy đổi thời gian xuất bản về múi giờ UTC, và thu thập danh sách tên chuyên mục từ thẻ `<category>`, Atom `term`/`label` hoặc Dublin Core `<dc:subject>`).
* **`FeedParseResult.java`** — Java `record` lưu kết quả sau khi parse một feed: danh sách `items` (`List<RssFeedItem>`) và số lượng mục bị bỏ qua do thiếu tiêu đề/đường dẫn (`skippedMalformed`).
* **`RssFeedItem.java`** — Java `record` biểu diễn một mục tin đã được làm sạch từ feed: `title`, `url`, `description`, `content`, `imageUrl`, `publishedAt` (`LocalDateTime`), `categories` (`List<String>`).
* **`RssCategoryResolver.java`** — `@Component` ánh xạ slug trên đường dẫn RSS (ví dụ: `.../rss/the-gioi.rss` → `the-gioi` → `"Thế giới"`) sang tên chuyên mục tiếng Việt thông qua từ điển ánh xạ sẵn. Trả về `null` đối với các feed tổng hợp (`trang-chu`, `tin-nong`, `home`, `index`) hoặc slug không nhận diện được.
* **`ArticlePageScraper.java`** — `@Component` sử dụng Jsoup tải trang HTML chi tiết của bài báo (timeout 7 giây, giả lập `User-Agent` trình duyệt để tránh bị chặn 403 bởi các báo như VnExpress).

  * **Trích xuất Breadcrumb:** Quét qua các bộ chọn CSS (`ul.breadcrumb li a`, `ol.breadcrumb li a`, `.breadcrumb li a`, `.path-nav a`, `.bread-crumb a`, `nav[aria-label=breadcrumb] a`), loại bỏ liên kết "Trang chủ"/"Home" và tiêu đề bài viết ở cuối; dự phòng bằng thẻ `meta[property=article:section]`.
  * **Trích xuất Nội dung:** Lấy nội dung từ `article.fck_detail:has(p)` hoặc `.detail-content:has(p)`, xóa bỏ các khối rác (`.box-tinlienquan`, `.banner`, `script`, `iframe`, `table`, `style`, nút chia sẻ mạng xã hội, khung bình luận...), chuyển đổi `<picture>`/`<video>` sang thẻ chuẩn, khử đoạn văn trùng lặp và chỉ giữ lại các thuộc tính an toàn (`href`, `src`, `alt`, `poster`, `controls`, `width`). Không bao giờ ném ngoại lệ ra ngoài mà trả về `ArticleScrapeResult.EMPTY` nếu có sự cố.
* **`ArticleScrapeResult.java`** — Java `record` đóng gói kết quả cào trang chi tiết: `breadcrumb` (`BreadcrumbResult`) và `content` (`String`), kèm hằng số `EMPTY`.
* **`BreadcrumbResult.java`** — Java `record` lưu danh sách các nút breadcrumb (`List<BreadcrumbNode>` với `name` và `slug`) biểu diễn chuỗi phân cấp chuyên mục từ cha đến con.
* **`CrawlController.java`** — `@RestController` ánh xạ tại `/api/crawl`, cung cấp API kích hoạt cào dữ liệu thủ công: `POST /api/crawl` (cào toàn bộ nguồn) và `POST /api/crawl/sources/{sourceId}` (cào một nguồn cụ thể).
* **`CrawlerConfig.java`** — `@Configuration` kích hoạt `@EnableScheduling` và `@EnableConfigurationProperties(CrawlerProperties.class)` để nạp cấu hình từ `application.properties`.
* **`CrawlerProperties.java`** — `@ConfigurationProperties(prefix = "crawler")` ánh xạ các tham số cấu hình: `connectTimeout` (`10s`), `readTimeout` (`15s`), `userAgent` (`news-ai-crawler/0.1`), `maxItemsPerFeed` (`200`), và nhóm `Scheduling` (`enabled=false`, `fixedDelay=PT1H`).
* **`CrawlResult.java`** — Java `record` báo cáo kết quả cào của một nguồn: `sourceId`, `sourceName`, `fetched`, `created`, `updated`, `unchanged`, `failed` và danh sách thông báo lỗi `errors` (`List<String>`).
* **`CrawlScheduler.java`** — `@Component` được kích hoạt có điều kiện khi `crawler.scheduling.enabled=true`, chạy định kỳ hàm `crawlAllScheduled()` theo chu kỳ `crawler.scheduling.fixed-delay` (mặc định tắt).
* **`RssCrawlException.java`** — Ngoại lệ unchecked đại diện cho lỗi tải hoặc phân tích cú pháp RSS feed.
* **`ArticleUrlNormalizer.java`** — Lớp tiện ích `final` chuẩn hóa URL để phát hiện trùng lặp: chuyển scheme và host về chữ thường, xóa bỏ fragment (`#...`), loại bỏ các tham số theo dõi (`utm_*`, `fbclid`, `gclid`), sắp xếp lại các tham số query theo thứ tự và cắt dấu gạch chéo `/` ở cuối.

---

#### Package `error` — Xử lý Ngoại lệ Tập trung

* **`ApiError.java`** — Java `record` chuẩn hóa định dạng JSON trả về khi có lỗi: `status` (`int`), `error`, `message`, `timestamp` (`LocalDateTime`), `path`.
* **`GlobalExceptionHandler.java`** — `@RestControllerAdvice` bắt và chuyển đổi toàn bộ ngoại lệ phát sinh trong ứng dụng thành phản hồi JSON `ApiError` đồng nhất (404 cho `ResourceNotFoundException` và `NoResourceFoundException`; 400 cho lỗi `@Valid`, sai kiểu tham số, JSON sai cú pháp hoặc `IllegalArgumentException`; 409 cho lỗi trùng lặp ràng buộc database `DataIntegrityViolationException`; 500 cho các lỗi hệ thống không mong muốn).
* **`ResourceNotFoundException.java`** — Ngoại lệ unchecked ném ra khi không tìm thấy tài nguyên theo ID, tự động định dạng thông báo `"<resource> not found with id: <id>"`.

---

#### Tài nguyên Cấu hình & Dữ liệu mẫu (`src/main/resources/`)

* **`application.properties`** — Khai báo cấu hình Spring Boot: kết nối PostgreSQL tại `jdbc:postgresql://localhost:5728/news_ai` với mật khẩu lấy từ biến môi trường `${DB_PASSWORD}`, bật `spring.jpa.hibernate.ddl-auto=update`, hiển thị câu lệnh SQL và thiết lập các tham số mặc định cho `crawler.*`.
* **`fixtures/`** — Chứa 3 file XML mẫu phục vụ kiểm thử tự động: `feed-vnexpress.xml` (59 bài), `feed-nhandan.xml` (50 bài), và `feed-thanhnien.xml` (50 bài).

---

#### Các file Kiểm thử Backend (`src/test/java/com/newsai/news_ai/`)

| Tên file                                      | Công dụng kiểm thử                                                                                            |
| :--------------------------------------------- | :---------------------------------------------------------------------------------------------------------------- |
| `NewsAiApplicationTests.java`                | Kiểm thử khởi tạo Spring ApplicationContext                                                                   |
| `article/ArticleServiceCrawlUpsertTest.java` | Kiểm thử logic tạo mới / cập nhật / giữ nguyên (`upsertFromCrawl`) và bảo vệ chuyên mục `MANUAL` |
| `article/ArticleServiceSearchTest.java`      | Kiểm thử tìm kiếm phân trang, ánh xạ DTO và các bộ lọc                                                 |
| `crawler/ArticlePageScraperTest.java`        | Kiểm thử bóc tách nội dung HTML và trích xuất chuỗi breadcrumb                                           |
| `crawler/ArticleUrlNormalizerTest.java`      | Kiểm thử chuẩn hóa URL và loại bỏ tham số tracking                                                        |
| `crawler/CrawlControllerTest.java`           | Kiểm thử phản hồi JSON của các endpoint `/api/crawl`                                                      |
| `crawler/CrawlerEndToEndTest.java`           | Khung kiểm thử luồng cào dữ liệu đầu-cuối (end-to-end)                                                   |
| `crawler/FeedItemMapperTest.java`            | Kiểm thử phân tích cú pháp RSS 2.0, Atom và Dublin Core                                                    |
| `crawler/FixtureProbeTest.java`              | Kiểm thử đọc dữ liệu từ các file XML mẫu trong `fixtures/`                                             |
| `crawler/RssCategoryResolverTest.java`       | Kiểm thử ánh xạ slug từ URL RSS sang tên chuyên mục tiếng Việt                                          |
| `crawler/RssCrawlerServiceTest.java`         | Kiểm thử điều phối cào dữ liệu và xử lý lỗi từng bài viết                                          |

*(Các thư viện phục vụ kiểm thử gồm `spring-boot-starter-webmvc-test` và `com.squareup.okhttp3:mockwebserver:4.12.0`).*

---

### Chi tiết các file mã nguồn Module AI Chatbot (`ai-chatbot/ai-chatbot/`)

Module AI Chatbot là một **dự án Maven Java 21 độc lập**, không phụ thuộc vào mã nguồn Backend và chỉ giao tiếp với Backend thông qua các REST API công khai (`GET /api/articles/search`, `GET /api/articles/{id}`, `GET /api/sources`, `GET /api/categories`).

* **`Main.java`** — Điểm khởi chạy của dịch vụ AI Chatbot. Đọc cấu hình từ `ChatbotConfig`, khởi tạo `NewsApiClient`, tạo bộ tóm tắt `ArticleSummarizer` (`LlmArticleSummarizer` nếu có `LLM_API_KEY`, hoặc tự động dùng chế độ tóm tắt trích xuất nếu không có key), khởi tạo `NewsChatbotService` và chạy ở một trong hai chế độ:

  * **Chế độ Web (mặc định):** Khởi động `ChatHttpServer` phục vụ giao diện `static/index.html` tại `http://localhost:8081`.
  * **Chế độ dòng lệnh (`--cli`):** Đọc câu hỏi trực tiếp từ `System.in` và in câu trả lời kèm trích dẫn ra màn hình console.
* **`web/ChatHttpServer.java`** — Máy chủ HTTP gọn nhẹ xây dựng trên JDK `com.sun.net.httpserver` (không dùng Spring). Cung cấp 2 route: `GET /` (trả về file giao diện `static/index.html` từ classpath) và `POST /api/chat` (nhận JSON `{"question": "...", "articleId": ...}`, gọi `NewsChatbotService.answer(question, articleId)` và trả về JSON `ChatAnswer`; xử lý các mã lỗi 400/500 hợp lệ).
* **`web/ChatRequestDto.java`** — Java `record` ánh xạ dữ liệu yêu cầu gửi tới `/api/chat`, gồm `question` (`String`) và `articleId` (`Long` — tùy chọn, dùng khi người dùng đang mở đọc một bài báo cụ thể).
* **`service/NewsChatbotService.java`** — Bộ điều phối trung tâm cho luồng hỏi – đáp:

  1. `answer(question)`: Phân tích câu hỏi thành `SearchPlan` qua `QueryAnalyzer`, truy xuất bài viết ứng viên qua `NewsApi`, tự động nới lỏng điều kiện ngày/chuyên mục nếu không tìm thấy kết quả, xếp hạng và tải nội dung chi tiết, lọc bỏ các bài có độ phủ từ khóa thấp, chọn ra `top-K` bài tốt nhất và gọi `ArticleSummarizer` để tổng hợp câu trả lời kèm trích dẫn đánh số.
  2. `answer(question, articleId)`: Chế độ tóm tắt theo ngữ cảnh bài đang đọc — gọi thẳng `GET /api/articles/{id}` để lấy bài báo hiện tại và tóm tắt (câu hỏi mặc định nếu để trống: *"Hãy tóm tắt chi tiết nội dung chính của bài báo này."*).
  3. `retrieve(plan)`: Gửi các truy vấn ứng viên tới Backend (từ cụm từ đầy đủ → cụm 2 từ → từ đơn), quét nhiều trang đối với từ đơn dễ nhiễu, và tự động kích hoạt cơ chế lọc bỏ dấu tiếng Việt phía client nếu truy vấn `LIKE` phân biệt dấu của Backend không trả về kết quả.
  4. `rankAndLoad(plan, items)`: Chấm điểm sơ bộ trên tiêu đề/mô tả; tải song song nội dung đầy đủ qua `getArticlesByIds`; làm sạch HTML bằng `HtmlCleaner`; chấm điểm lại trên toàn văn và áp dụng ngưỡng độ phủ `MIN_COVERAGE = 0.5`.
  5. `catalog()`: Lưu cache danh sách nguồn báo (`/api/sources`) và chuyên mục (`/api/categories`) trong 10 phút (thử lại sau 1 phút nếu lỗi) để hỗ trợ nhận diện tên báo/chuyên mục trong câu hỏi.
* **`service/QueryAnalyzer.java`** — Chuyển đổi câu hỏi ngôn ngữ tự nhiên thành kế hoạch tìm kiếm `SearchPlan`: bóc tách khoảng thời gian (các cụm từ tiếng Việt như `hôm nay`, `ngày 5/11`, `tuần này`, định dạng ISO, `N ngày qua`), nhận diện tên tòa soạn từ danh sách `/api/sources`, nhận diện bộ lọc chuyên mục từ `/api/categories`, lọc từ dừng tiếng Việt (*stop words*), giữ nguyên chữ hoa cho từ viết tắt (`AI`, `EU`) và sinh tối đa 6 truy vấn ứng viên gửi xuống Backend.
* **`service/RelevanceScorer.java`** — Tính điểm mức độ liên quan của bài báo đối với các từ khóa trong câu hỏi: khớp tiêu đề (trọng số `3`), khớp mô tả (trọng số `2`), khớp nội dung chính (trọng số `0.5 × số lần xuất hiện`, tối đa `6`), cộng thêm điểm thưởng khi các từ khóa đứng liền kề tạo thành cụm từ khớp chính xác (tiêu đề `+12`, mô tả `+8`, nội dung `+4`). Đồng thời tính tỷ lệ độ phủ từ khóa (`coverage`).
* **`service/ArticleSummarizer.java`** — Interface chuẩn hóa hành vi tóm tắt: `summarize(question, articles) → String`, cho phép hoán đổi linh hoạt giữa các thuật toán tóm tắt khác nhau.
* **`service/ExtractiveArticleSummarizer.java`** — Bộ tóm tắt trích xuất ngoại tuyến (không cần API key, không gọi mạng). Sử dụng câu mô tả của tòa soạn làm câu mở đầu, tách nội dung bài báo thành từng câu, chấm điểm từng câu dựa trên tần suất từ khóa + mức độ khớp câu hỏi + vị trí xuất hiện, loại bỏ các câu trùng ý và giữ nguyên trật tự gốc. Kết quả được đánh số `[1]`, `[2]`, … khớp với danh sách trích dẫn.
* **`service/LlmArticleSummarizer.java`** — Gọi REST API `generateContent` của Google Gemini (`https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent`). Tích hợp cơ chế **HTTP retry** (2 lần thử lại với thời gian chờ tăng dần từ 1.5 giây khi gặp lỗi 429/503) và **fallback đa model** (thử model được cấu hình, sau đó lần lượt chuyển qua `gemini-3.5-flash-lite`, `gemini-3.1-flash-lite`, `gemini-3.6-flash`, `gemini-3.8-flash`, `gemma-4-31b-it`). Nếu không có API key hoặc tất cả model đều lỗi, tự động chuyển về `ExtractiveArticleSummarizer`. Prompt ràng buộc AI trả lời bằng tiếng Việt ngắn gọn (3–4 gạch đầu dòng), chỉ dựa trên dữ liệu được cung cấp và đánh số nguồn `[1]`, `[2]`.
* **`config/ChatbotConfig.java`** — Đọc cấu hình từ các biến môi trường (`NEWS_AI_BASE_URL`, `NEWS_AI_TOP_K`, `CHATBOT_PORT`, `LLM_API_KEY`, `LLM_MODEL`).
* **`client/NewsApi.java`** — Interface định nghĩa hợp đồng giao tiếp giữa Chatbot và Backend (`searchArticles`, `getArticlesByIds`, `listSources`, `listCategories`), thuận tiện cho việc viết unit test bằng dữ liệu giả lập.
* **`client/NewsApiClient.java`** — Triển khai `NewsApi` bằng JDK `java.net.http.HttpClient` và Jackson. Thực thi các lệnh gọi REST tới Backend, trong đó `getArticlesByIds` sử dụng thread pool 4 luồng daemon để tải song song chi tiết nhiều bài báo cùng lúc. Ném `NewsApiException` khi gặp mã lỗi HTTP `>= 400`, timeout hoặc lỗi mạng.
* **`client/NewsApiException.java`** — Ngoại lệ unchecked đại diện cho các lỗi phát sinh khi giao tiếp với REST API của Backend.
* **`client/SearchRequest.java`** — Java `record` đóng gói các tham số truy vấn gửi tới `GET /api/articles/search` (`keyword`, `sourceId`, `categoryId`, `publishedFrom`, `publishedTo`, `page`, `size`).
* **`client/dto/`** — Nhóm DTO ánh xạ dữ liệu JSON từ Backend:

  * `ArticleDetailDto.java`: Ánh xạ chi tiết bài báo từ `GET /api/articles/{id}`.
  * `ArticleSearchItemDto.java` & `ArticleSearchResponseDto.java`: Ánh xạ kết quả tìm kiếm phân trang từ `GET /api/articles/search`.
  * `NamedItemDto.java`: Ánh xạ cặp `id` và `name` từ `/api/sources` và `/api/categories`.
* **`model/`** — Nhóm đối tượng dữ liệu nội bộ của Chatbot:

  * `ArticleContext.java`: Ngữ cảnh bài báo đã được làm sạch HTML (`id`, `title`, `sourceName`, `url`, `publishedAt`, `description`, `paragraphs`).
  * `ChatAnswer.java`: Đối tượng kết quả trả về cho người dùng gồm nội dung tóm tắt `summary` và danh sách trích dẫn `citations`.
  * `Citation.java`: Thông tin trích dẫn nguồn của một bài báo (`articleId`, `title`, `sourceName`, `url`, `publishedAt` định dạng `dd/MM/yyyy`).
  * `SearchPlan.java`: Kế hoạch tìm kiếm sau khi phân tích câu hỏi (`keywords`, `terms`, `queries`, `from`, `to`, `categoryIds`, `outlets`, `latest`, cùng các hàm hỗ trợ nới lỏng điều kiện lọc).
* **`text/`** — Nhóm tiện ích xử lý văn bản tiếng Việt và HTML:

  * `HtmlCleaner.java`: Xóa bỏ comment HTML, các thẻ khối rác (`script`, `style`, `figure`, `video`...), chuyển thẻ khối thành xuống dòng, giải mã thực thể HTML, lọc bỏ các dòng chú thích thừa (`Ảnh:`, `Video:`, `Nguồn:`, `Xem thêm`...) và chữ ký tác giả ở cuối bài để trích xuất danh sách đoạn văn sạch.
  * `TextUtils.java`: Các hàm xử lý chuỗi tiếng Việt thuần Java: chuẩn hóa Unicode NFC, bỏ dấu tiếng Việt `fold()` (giữ nguyên độ dài chuỗi để ánh xạ vị trí regex), tách từ, giải mã HTML entities, tách câu (nhận diện chính xác các từ viết tắt như `TP.`, `PGS.`, `GS.`) và cắt ngắn văn bản `clip()`.
* **`resources/static/index.html`** — Giao diện web độc lập của dịch vụ AI Chatbot (HTML/CSS/JS thuần, không dùng framework), gọi trực tiếp `POST /api/chat` và hiển thị câu trả lời kèm liên kết trích dẫn.

---

### Chi tiết các file mã nguồn Frontend (`frontend/`)

Ứng dụng Frontend được xây dựng bằng **React 19 + TypeScript + Vite** tại thư mục `frontend/`. Máy chủ phát triển Vite cấu hình proxy chuyển tiếp `/api` tới `http://localhost:8080` (Backend) và `/chatbot-api` tới `http://localhost:8081` (Chatbot, tự động viết lại đường dẫn thành `/api`).

* **`src/main.tsx`** — Điểm khởi chạy của ứng dụng React, kết xuất component `<App />` bên trong `<StrictMode>` vào phần tử `#root`.
* **`src/App.tsx`** — Cấu hình định tuyến bằng `react-router-dom`:
  * `/` → `NewsPage` (truyền callback mở bài báo và mở khung chat)
  * `/article/:id` → `ArticleDetail`
  * `/chat` → Chuyển hướng về `/`
  * Hiển thị `<ChatbotWidget />` ở cấp toàn cục để người dùng có thể trò chuyện ở bất kỳ trang nào.
* **`src/api/client.ts`** — Khởi tạo 2 instance Axios: `apiClient` (`baseURL: '/api'`) và `chatClient` (`baseURL: 'http://localhost:8081'`), cung cấp object `NewsAPI` với các hàm `searchArticles`, `getArticle`, `getCategories`.
* **`src/api/articles.ts`** — Các hàm gọi API bằng `fetch` phục vụ các trang tin tức: `getCategories()`, `getSources()`, `searchArticles(params)`, `getArticleById(id)`, kèm định nghĩa các kiểu dữ liệu `Category`, `Source`, `SearchParams`, `ArticleDetail`.
* **`src/api/chatbot.ts`** — Hàm `askChatbot(question, articleId?)` gửi yêu cầu `POST` tới `/chatbot-api/chat` với body `{question, articleId}` và trả về `ChatAnswer` (hỗ trợ biến môi trường `VITE_CHATBOT_API_URL` khi triển khai production).
* **`src/types/articles.ts`, `src/types/chatbot.ts`, `src/types/index.ts`** — Khai báo các interface/type TypeScript dùng chung cho bài báo, chuyên mục, nguồn báo, phân trang và phản hồi chatbot.
* **`src/lib/articleFormat.ts`** — Các hàm tiện ích xử lý hiển thị bài viết: `stripHtmlToText(html)` (xóa thẻ HTML, giải mã ký tự đặc biệt) và `extractFirstImageUrl(html)` (lấy URL ảnh đầu tiên trong nội dung HTML làm ảnh dự phòng).
* **`src/components/Layout.tsx`** — Khung bố cục chung gồm thanh header dính trên cùng (kèm ô tìm kiếm điều hướng tới `/search?keyword=...`), vùng nội dung chính `<Outlet />` và chân trang footer.
* **`src/components/Navbar.tsx`** — Thanh điều hướng chuyên mục đa cấp: lọc danh mục gốc, sắp xếp theo danh sách ưu tiên tiếng Việt (`PREFERRED_ROOT_ORDER`) rồi theo bảng chữ cái A–Z, gom nhóm danh mục con theo `parentId` và hiển thị menu thả xuống (`▾`) khi rê chuột.
* **`src/components/ChatbotWidget.tsx`** — Cửa sổ chat AI nổi ở góc màn hình. Tự động nhận diện `articleId` từ đường dẫn `/article/:id` để gửi kèm ngữ cảnh bài báo đang đọc, hiển thị tin nhắn chào mừng, danh sách trích dẫn bài báo, hiệu ứng đang nhập và thông báo lỗi thân thiện nếu dịch vụ Chatbot ở cổng `8081` chưa khởi động.
* **`src/pages/NewsPage.tsx`** — Trang bảng tin chính: tải danh sách chuyên mục, hiển thị danh sách bài báo có phân trang (12 bài/trang), hỗ trợ lọc theo từ khóa, chuyên mục, khoảng ngày (`from`/`to`) và đồng bộ trạng thái bộ lọc lên thanh địa chỉ URL thông qua `useSearchParams`.
* **`src/pages/ArticleDetail.tsx`** — Trang đọc chi tiết bài báo tại `/article/:id`: hiển thị chuyên mục, nguồn báo, ngày xuất bản, link bài gốc, hộp gợi ý tóm tắt nhanh bằng AI Chatbot, nội dung HTML đầy đủ (`dangerouslySetInnerHTML`) và thanh bên gợi ý các bài viết cùng chuyên mục.
* **`src/pages/ArticleDetailPage.tsx`** — Component trang chi tiết bài báo thay thế (nhận `articleId` qua props), tích hợp thanh breadcrumb đầy đủ (Trang chủ → chuyên mục cha → chuyên mục con), ước tính thời gian đọc (`wordCount / 200`), nút sao chép liên kết và danh sách bài liên quan.
* **`src/pages/ChatPage.tsx`** — Giao diện trang trò chuyện toàn màn hình với các câu hỏi gợi ý mẫu và danh sách trích dẫn (hiện tại route `/chat` được cấu hình chuyển hướng về trang chủ).
* **`src/pages/Home.tsx`** — Trang chủ dạng tạp chí với một bài nổi bật cỡ lớn (hero card) và lưới các bài viết mới nhất.
* **`src/pages/Search.tsx`** — Trang kết quả tìm kiếm chuyên biệt theo từ khóa với bộ đếm số lượng kết quả và danh sách thẻ bài viết.
* **`vite.config.ts`, `tailwind.config.js`, `postcss.config.js`, `tsconfig*.json`, `index.html`** — Các file cấu hình Vite proxy, Tailwind CSS, PostCSS, trình biên dịch TypeScript và khung HTML gốc.

---

## Các tính năng hiện có (Phân tích chi tiết luồng hoạt động)

### 1. Thu thập & Bóc tách dữ liệu tin tức (RSS Crawler & Web Scraper)

**Luồng xử lý đầu-cuối (End-to-End):**

1. **Đăng ký nguồn tin:** Tạo một `Source` mới qua `POST /api/sources` với `name`, `baseUrl` và `rssUrl`.
2. **Kích hoạt cào dữ liệu:** Gọi `POST /api/crawl` hoặc `POST /api/crawl/sources/{id}` để chạy `RssCrawlerService.crawlSource`.
3. **Tải RSS Feed:** `RssFeedFetcher.fetch(rssUrl)` tải luồng XML bằng `RestClient` trên JDK `HttpClient`, tự động theo dõi redirect, áp dụng timeout từ `CrawlerProperties` và gửi header `User-Agent: news-ai-crawler/0.1`.
4. **Phân tích XML:** `FeedItemMapper.parse` dùng thư viện ROME đọc RSS 2.0/Atom và tạo danh sách `RssFeedItem` (làm sạch tiêu đề, chuẩn hóa URL tuyệt đối, loại bỏ thẻ HTML trong mô tả, lấy `content:encoded`, lấy ảnh từ `<enclosure>`, quy đổi thời gian về UTC, đọc thẻ `<category>` / Atom / Dublin Core). Các mục thiếu tiêu đề hoặc đường dẫn sẽ bị bỏ qua và thống kê lại.
5. **Giới hạn số lượng:** Cắt danh sách tối đa theo cấu hình `maxItemsPerFeed` (`200` bài/feed).
6. **Khử trùng lặp:** Sử dụng `HashSet` chứa `canonicalUrl` trong bộ nhớ để chặn trùng lặp ngay trong một lần chạy, kết hợp tra cứu `canonicalUrl` dưới database để chống trùng lặp xuyên suốt các lần chạy trước đó.
7. **Chuẩn hóa URL:** `ArticleUrlNormalizer.normalize(url)` chuyển scheme và host về chữ thường, xóa `#fragment`, loại bỏ tham số tracking (`utm_*`, `fbclid`, `gclid`), sắp xếp tham số query và xóa dấu `/` cuối. Trường `url` gốc vẫn được giữ nguyên vẹn.
8. **Tạo mới / Cập nhật (`Upsert`):** `ArticleService.upsertFromCrawl` tìm bài báo theo `canonicalUrl` (hoặc `url` gốc đối với dữ liệu cũ và tự động điền bù `canonicalUrl`). Nếu chưa có sẽ tạo mới (`CREATED`); nếu đã có sẽ so sánh các trường do crawler quản lý (`title`, `description`, `content`, `imageUrl`, `publishedAt`, `category`) — chỉ cập nhật khi có sự thay đổi thực sự (`UPDATED`), ngược lại đánh dấu `UNCHANGED`. Mốc `lastCrawledAt` luôn được cập nhật mỗi lần quét.
9. **Cô lập lỗi từng bài:** Mỗi bài báo được lưu trong một transaction riêng biệt; nếu xảy ra xung đột ghi đồng thời (`DataIntegrityViolationException`), hệ thống tự động thử lại 1 lần. Mọi lỗi đều được ghi nhận vào `CrawlResult.errors` mà không làm gián đoạn toàn bộ quá trình.
10. **Cào toàn văn HTML (chỉ áp dụng cho bài mới):** Đối với bài báo mới, `ArticlePageScraper.scrape` tải trang web gốc (timeout 7 giây, giả lập User-Agent trình duyệt), bóc tách breadcrumb và nội dung chính, xóa các thẻ quảng cáo/rác, khử đoạn văn trùng lặp và lọc thuộc tính HTML an toàn.
11. **Xây dựng cây chuyên mục đa cấp:** Các nút trong breadcrumb được duyệt tuần tự từ gốc đến ngọn thông qua `findOrCreateCategory(name, slug, parent)` để tạo cấu trúc phân cấp cha–con trong bảng `categories`, sau đó gán chuyên mục sâu nhất cho bài báo. Nếu trang không có breadcrumb, hệ thống dùng `RssCategoryResolver` để suy luận chuyên mục từ slug của URL RSS.
12. **Trả về báo cáo:** Trả về JSON `CrawlResult(sourceId, sourceName, fetched, created, updated, unchanged, failed, errors)`.

### 2. Quản lý bài viết & Phân cấp chuyên mục đa tầng

* Thực thể `Category` sử dụng quan hệ tự tham chiếu `@ManyToOne parent`, cho phép mở rộng cây chuyên mục không giới hạn độ sâu (ví dụ: *Khoa học công nghệ* → *AI*).
* Các phương thức `findByNameAndParent` và `findBySlugAndParent` giúp phân biệt chính xác các chuyên mục trùng tên nhưng thuộc các chuyên mục cha khác nhau.
* Khi người dùng lọc bài viết theo một chuyên mục cha, `ArticleService.collectDescendantCategoryIds` thực hiện **duyệt cây theo chiều rộng (BFS)** bắt đầu từ chuyên mục đó để thu thập toàn bộ ID của các chuyên mục con và cháu bên dưới, sau đó truy vấn bằng điều kiện `category.id IN (descendantIds)`. Nhờ vậy, khi chọn chuyên mục cha, toàn bộ bài viết thuộc các chuyên mục con đều được hiển thị đầy đủ.
* Enum `CategorySource` (`MANUAL` / `CRAWLER`) bảo vệ dữ liệu phân loại: các bài viết đã được gán chuyên mục thủ công (`MANUAL`) sẽ không bao giờ bị crawler ghi đè ở các lần chạy sau.

### 3. Tìm kiếm & Lọc bài viết

* **Endpoint:** `GET /api/articles/search?keyword=&sourceId=&categoryId=&publishedFrom=&publishedTo=&page=0&size=20`
* **Từ khóa (`keyword`):** Tìm kiếm không phân biệt hoa thường (có escape ký tự đặc biệt `LIKE`) trên cả 3 trường `title`, `description` và `content`.
* **Nguồn báo (`sourceId`):** Lọc chính xác theo ID nguồn báo.
* **Chuyên mục (`categoryId`):** Tự động mở rộng sang toàn bộ chuyên mục con/cháu bằng thuật toán BFS.
* **Khoảng thời gian (`publishedFrom`, `publishedTo`):** Hỗ trợ định dạng ngày `yyyy-MM-dd` (tự động bao phủ trọn vẹn từ `00:00:00` đến `23:59:59`) hoặc ngày giờ ISO. Kiểm tra chặt chẽ `from <= to`.
* **Phân trang & Sắp xếp:** Tham số `page` (`>= 0`, mặc định `0`), `size` (`1–50`, mặc định `20` ở Backend, `12` ở Frontend). Sắp xếp mặc định theo `publishedAt DESC, id DESC`. Trả về `ArticleSearchResponse` chứa danh sách DTO gọn nhẹ `ArticleSearchItem` (không bao gồm toàn văn `content` để tối ưu tốc độ tải trang).

### 4. Trợ lý AI Chatbot & Tóm tắt bài báo

**Luồng xử lý câu hỏi (Web hoặc CLI):**

1. **Phân tích truy vấn:** `QueryAnalyzer.analyze` bóc tách khoảng thời gian (tiếng Việt tự nhiên như `hôm nay`, `tuần này`, `ngày 5/11`...), tên nguồn báo, chuyên mục và các từ khóa trọng tâm (loại bỏ từ dừng, giữ nguyên từ viết tắt như `AI`), sinh ra tối đa 6 truy vấn ứng viên.
2. **Truy xuất dữ liệu:** `NewsChatbotService.retrieve` gọi `GET /api/articles/search` cho từng truy vấn ứng viên (quét tối đa 4 trang đối với từ khóa đơn). Nếu truy vấn `LIKE` có dấu của Backend không trả về kết quả, hệ thống tự động tải danh sách bài mới nhất và lọc đối chiếu không dấu ở phía Chatbot.
3. **Nới lỏng điều kiện lọc:** Nếu truy vấn có ràng buộc ngày tháng nhưng không có bài phù hợp, hệ thống tự động thử tìm lại không giới hạn ngày và thông báo cho người dùng; nếu lọc theo chuyên mục không ra kết quả, hệ thống chuyển tên chuyên mục thành từ khóa tìm kiếm.
4. **Xếp hạng & Tải toàn văn:** `RelevanceScorer` chấm điểm sơ bộ dựa trên tiêu đề và mô tả; tải song song nội dung đầy đủ của các bài ứng viên qua `GET /api/articles/{id}`; dùng `HtmlCleaner` loại bỏ thẻ HTML và chấm điểm lại trên toàn văn kèm bộ lọc độ phủ từ khóa (`MIN_COVERAGE = 0.5`).
5. **Tóm tắt nội dung:**
   * *Chế độ mặc định (ngoại tuyến):* `ExtractiveArticleSummarizer` trích xuất câu mở đầu và các câu chứa nhiều từ khóa quan trọng nhất của từng bài, loại bỏ câu trùng lặp và đánh số `[1]`, `[2]`, …
   * *Chế độ nâng cao (Google Gemini API):* `LlmArticleSummarizer` gửi ngữ cảnh bài báo tới Gemini REST API kèm cơ chế retry (2 lần, backoff từ 1.5s) và fallback qua nhiều model dự phòng; tự động quay về chế độ extractive nếu mất kết nối hoặc hết hạn mức API.
6. **Ngữ cảnh bài đang đọc (Active Reading Context):** Khi người dùng mở trang chi tiết `/article/:id` và bấm chat, Frontend tự động gửi kèm `articleId` để Chatbot tóm tắt trực tiếp bài báo đang mở.
7. **Phản hồi kèm trích dẫn:** Trả về `ChatAnswer{summary, citations}` với từng `Citation` chứa `articleId`, `title`, `sourceName`, `url` và `publishedAt` (`dd/MM/yyyy`), đánh số khớp với nội dung tóm tắt.
8. **Bộ nhớ đệm danh mục (Catalog Cache):** Danh sách `/api/sources` và `/api/categories` được cache trong 10 phút (thử lại sau 1 phút nếu lỗi) để tăng tốc độ phân tích câu hỏi.

### 5. Giao diện người dùng (Frontend UI/UX)

* **Bố cục (`Layout`):** Thanh header dính cố định kèm ô tìm kiếm toàn trang, vùng hiển thị nội dung động qua `Outlet` và footer.
* **Thanh điều hướng đa cấp (`Navbar`):** Nhóm các chuyên mục theo quan hệ cha–con, sắp xếp các chuyên mục gốc theo thứ tự ưu tiên tiếng Việt (`PREFERRED_ROOT_ORDER`) rồi theo bảng chữ cái A–Z, hiển thị mũi tên `▾` và menu thả xuống cho các chuyên mục có danh mục con.
* **Trang bảng tin (`NewsPage`):** Lưới thẻ tin tức có ảnh đại diện (tự động lấy ảnh đầu tiên trong mô tả nếu thiếu `imageUrl`), nhãn nguồn báo/chuyên mục, mô tả rút gọn, ngày giờ định dạng `vi-VN`, phân trang và bộ lọc đồng bộ hoàn toàn với URL query params.
* **Trang chi tiết bài báo (`ArticleDetail`):** Hiển thị nội dung HTML đầy đủ, liên kết về bài báo gốc, danh sách bài viết cùng chuyên mục và hộp gợi ý sử dụng AI Chatbot.
* **Widget Chat AI (`ChatbotWidget`):** Cửa sổ chat nổi có thể đóng/mở linh hoạt, tự động nhận diện ID bài báo đang xem từ route để hỗ trợ tóm tắt tức thì, hiển thị danh sách trích dẫn có thể bấm để chuyển trang.

---

## Danh sách API Endpoints

### Core Backend — Spring Boot (Cổng `8080`)

#### Quản lý Bài viết — `/api/articles`

| Phương thức | Endpoint                                | Tham số / Request Body                                                                                                                                            | Mô tả chức năng                                                             |
| :------------- | :-------------------------------------- | :----------------------------------------------------------------------------------------------------------------------------------------------------------------- | :------------------------------------------------------------------------------ |
| `GET`        | `/api/articles`                       | —                                                                                                                                                                 | Lấy toàn bộ danh sách bài viết                                            |
| `GET`        | `/api/articles/search`                | Query: `keyword`, `sourceId`, `categoryId`, `publishedFrom`, `publishedTo`, `page` (mặc định `0`), `size` (mặc định `20`, tối đa `50`) | Tìm kiếm đa điều kiện có phân trang; trả về `ArticleSearchResponse` |
| `GET`        | `/api/articles/{id}`                  | Path: `id`                                                                                                                                                       | Lấy chi tiết bài viết theo ID (bao gồm toàn văn `content`)             |
| `GET`        | `/api/articles/source/{sourceId}`     | Path: `sourceId`                                                                                                                                                 | Lấy danh sách bài viết thuộc một nguồn báo                              |
| `GET`        | `/api/articles/category/{categoryId}` | Path: `categoryId`                                                                                                                                               | Lấy danh sách bài viết thuộc một chuyên mục (gồm cả chuyên mục con) |
| `GET`        | `/api/articles/by-url`                | Query: `url`                                                                                                                                                     | Tìm bài viết theo đường dẫn URL gốc                                     |
| `POST`       | `/api/articles`                       | Body: `Article` JSON (`@Valid`)                                                                                                                                | Tạo mới một bài viết thủ công                                            |
| `PUT`        | `/api/articles/{id}`                  | Path: `id`, Body: `Article` JSON (`@Valid`)                                                                                                                  | Cập nhật thông tin bài viết                                                |
| `DELETE`     | `/api/articles/{id}`                  | Path: `id`                                                                                                                                                       | Xóa bài viết (trả về `204 No Content`)                                   |

#### Quản lý Nguồn báo — `/api/sources`

| Phương thức | Endpoint              | Tham số / Request Body                          | Mô tả chức năng                   |
| :------------- | :-------------------- | :----------------------------------------------- | :------------------------------------ |
| `GET`        | `/api/sources`      | —                                               | Lấy danh sách tất cả nguồn báo  |
| `GET`        | `/api/sources/{id}` | Path: `id`                                     | Lấy thông tin nguồn báo theo ID   |
| `POST`       | `/api/sources`      | Body: `Source` JSON (`@Valid`)               | Đăng ký mới một nguồn báo      |
| `PUT`        | `/api/sources/{id}` | Path: `id`, Body: `Source` JSON (`@Valid`) | Cập nhật thông tin nguồn báo     |
| `DELETE`     | `/api/sources/{id}` | Path: `id`                                     | Xóa nguồn báo (`204 No Content`) |

#### Quản lý Chuyên mục — `/api/categories`

| Phương thức | Endpoint                 | Tham số / Request Body                            | Mô tả chức năng                    |
| :------------- | :----------------------- | :------------------------------------------------- | :------------------------------------- |
| `GET`        | `/api/categories`      | —                                                 | Lấy danh sách toàn bộ chuyên mục |
| `GET`        | `/api/categories/{id}` | Path: `id`                                       | Lấy thông tin chuyên mục theo ID   |
| `POST`       | `/api/categories`      | Body: `Category` JSON (`@Valid`)               | Tạo mới một chuyên mục            |
| `PUT`        | `/api/categories/{id}` | Path: `id`, Body: `Category` JSON (`@Valid`) | Cập nhật tên chuyên mục           |
| `DELETE`     | `/api/categories/{id}` | Path: `id`                                       | Xóa chuyên mục (`204 No Content`) |

#### Điều khiển Thu thập Dữ liệu — `/api/crawl`

| Phương thức | Endpoint                          | Tham số           | Mô tả chức năng                                                                                                |
| :------------- | :-------------------------------- | :----------------- | :----------------------------------------------------------------------------------------------------------------- |
| `POST`       | `/api/crawl`                    | —                 | Kích hoạt cào dữ liệu cho tất cả nguồn báo có `rssUrl`; trả về `List<CrawlResult>`                 |
| `POST`       | `/api/crawl/sources/{sourceId}` | Path: `sourceId` | Kích hoạt cào dữ liệu cho một nguồn báo cụ thể; trả về `CrawlResult` (`404` nếu không tồn tại) |

> **Định dạng phản hồi lỗi:** Mọi lỗi từ Backend đều được chuẩn hóa dưới dạng `ApiError{status, error, message, timestamp, path}` với các mã trạng thái HTTP `400` (dữ liệu không hợp lệ), `404` (không tìm thấy), `409` (trùng lặp dữ liệu duy nhất) và `500` (lỗi hệ thống).

---

### AI Chatbot Service — Java Độc Lập (Cổng `8081`)

| Phương thức | Endpoint      | Tham số / Request Body                                     | Mô tả chức năng                                                                                                                                                              |
| :------------- | :------------ | :---------------------------------------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `GET`        | `/`         | —                                                          | Phục vụ giao diện web độc lập của AI Chatbot (`static/index.html`)                                                                                                      |
| `POST`       | `/api/chat` | Body JSON: `{ "question": string, "articleId?": number }` | Đặt câu hỏi cho AI Chatbot; trả về `ChatAnswer{summary, citations[]}`. Tham số tùy chọn `articleId` kích hoạt chế độ tóm tắt theo bài báo đang mở đọc. |

*(Trên Frontend, endpoint này được gọi qua Vite proxy tại đường dẫn `/chatbot-api/chat` → `http://localhost:8081/api/chat`).*

---

## Hướng dẫn cài đặt & Khởi chạy (Local Setup & Installation Guide)

### Yêu cầu môi trường (Prerequisites)

| Công cụ / Môi trường  | Phiên bản yêu cầu | Ghi chú                                                                                                                                                            |
| :------------------------- | :-------------------: | :------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **JDK (Backend)**    |        `25`        | File `pom.xml` gốc cấu hình `<java.version>25</java.version>`                                                                                                |
| **JDK (AI Chatbot)** |        `21`        | Module `ai-chatbot/ai-chatbot/pom.xml` biên dịch mục tiêu Java 21                                                                                             |
| **Maven**            |       `3.8+`       | Tùy chọn — dự án đã tích hợp sẵn Maven Wrapper (`mvnw` / `mvnw.cmd`)                                                                                  |
| **Node.js**          |     `LTS (18+)`     | Dùng để chạy Frontend (`frontend/package.json`)                                                                                                               |
| **npm**              |   Đi kèm Node.js   | Cài đặt các gói thư viện Frontend                                                                                                                            |
| **PostgreSQL**       |        `14+`        | Cơ sở dữ liệu tên `news_ai`, cấu hình chạy tại cổng **`5728`**                                                                                  |
| **Gemini API Key**   |      Tùy chọn      | Chỉ cần thiết nếu muốn bật tính năng tóm tắt bằng Gemini LLM; chế độ tóm tắt trích xuất (extractive) hoạt động hoàn toàn không cần API key |

Kiểm tra nhanh môi trường trên terminal:

```powershell
java -version
node --version
npm --version
```

### Cấu hình hệ thống

#### 1. Khởi tạo cơ sở dữ liệu PostgreSQL

Tạo database `news_ai` (qua pgAdmin Query Tool hoặc công cụ dòng lệnh `psql`):

```sql
CREATE DATABASE news_ai;
```

Cấu hình kết nối tại `src/main/resources/application.properties`:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5728/news_ai
spring.datasource.username=postgres
spring.datasource.password=${DB_PASSWORD}
spring.jpa.hibernate.ddl-auto=update
```

* Lưu ý cổng kết nối mặc định trong cấu hình dự án là **`5728`** (khác với cổng mặc định `5432` của PostgreSQL).
* Thiết lập `ddl-auto=update` sẽ tự động khởi tạo/cập nhật các bảng `articles`, `sources`, `categories` khi Backend khởi động lần đầu.
* Mật khẩu cơ sở dữ liệu được truyền qua biến môi trường `DB_PASSWORD` — tuyệt đối không ghi cứng mật khẩu vào mã nguồn.

#### 2. Thiết lập biến môi trường mật khẩu Database (PowerShell)

```powershell
$env:DB_PASSWORD="YOUR_POSTGRES_PASSWORD"
```

#### 3. Các biến môi trường cho AI Chatbot (Tùy chọn)

Thiết lập các biến sau trong cửa sổ terminal chạy Chatbot trước khi khởi chạy file `.jar`:

| Biến môi trường  | Ý nghĩa                                                               | Giá trị mặc định                                                         |
| :------------------- | :---------------------------------------------------------------------- | :---------------------------------------------------------------------------- |
| `NEWS_AI_BASE_URL` | Địa chỉ gốc của Core Backend                                       | `http://localhost:8080`                                                     |
| `NEWS_AI_TOP_K`    | Số lượng bài báo tối đa dùng làm ngữ cảnh cho mỗi câu hỏi | `5`                                                                         |
| `CHATBOT_PORT`     | Cổng chạy máy chủ web của AI Chatbot                               | `8081`                                                                      |
| `LLM_API_KEY`      | Khóa API Google Gemini (tùy chọn)                                    | Không đặt → chạy chế độ trích xuất ngoại tuyến                    |
| `LLM_MODEL`        | Tên model Gemini sử dụng                                             | `gemini-3.8-flash` (khai báo trong `LlmArticleSummarizer.DEFAULT_MODEL`) |

Ví dụ thiết lập trên PowerShell:

```powershell
$env:LLM_API_KEY="AIzaSy...your_api_key..."
$env:LLM_MODEL="gemini-3.8-flash"
$env:CHATBOT_PORT="8081"
```

### Đóng gói & Khởi chạy (Build & Run)

Khởi động các dịch vụ theo đúng thứ tự: **(1) Core Backend → (2) Frontend → (3) AI Chatbot**.

#### Bước 1 — Khởi chạy Core Backend (Spring Boot, Cổng `8080`)

```powershell
cd D:\PRJ\news-ai
$env:DB_PASSWORD="YOUR_POSTGRES_PASSWORD"
.\mvnw.cmd spring-boot:run
```

Kiểm tra hoạt động của Backend:

```text
GET http://localhost:8080/api/articles/search?page=0&size=20
```

#### Bước 2 — Khởi chạy Frontend (React + Vite, Cổng `5173`)

Mở cửa sổ terminal thứ hai (trong khi Backend đang chạy):

```powershell
cd D:\PRJ\news-ai\frontend
npm install
npm run dev
```

Truy cập địa chỉ `http://localhost:5173` trên trình duyệt. Vite sẽ tự động chuyển tiếp các yêu cầu `/api` sang cổng `8080` và `/chatbot-api` sang cổng `8081`.

#### Bước 3 — Đóng gói & Khởi chạy AI Chatbot (Cổng `8081`)

Mở cửa sổ terminal thứ ba:

```powershell
cd D:\PRJ\news-ai\ai-chatbot\ai-chatbot
.\mvnw.cmd package -DskipTests
java -jar target\ai-chatbot-0.1.0.jar
```

Thông báo hiển thị trên console khi khởi động thành công:

```text
=== News AI Chatbot (web) ===
Backend  : http://localhost:8080
Chat UI  : http://localhost:8081
Mo duong link tren bang trinh duyet de chat.
```

* **Giao diện Web độc lập:** Truy cập `http://localhost:8081`.
* **Chế độ dòng lệnh (CLI):** `java -jar target\ai-chatbot-0.1.0.jar --cli`

### Kiểm thử (Testing)

**Chạy toàn bộ Unit Test của Backend:**

```powershell
cd D:\PRJ\news-ai
.\mvnw.cmd test
```

**Chạy một lớp kiểm thử cụ thể:**

```powershell
.\mvnw.cmd "-Dtest=ArticleServiceSearchTest" test
```

**Quy trình kiểm tra nhanh (Smoke Test) sau khi khởi động:**

1. Gọi `GET http://localhost:8080/api/articles/search?page=0&size=20` → nhận mã `200 OK`.
2. Tạo nguồn báo qua `POST /api/sources` kèm `rssUrl` hợp lệ, sau đó gọi `POST /api/crawl/sources/{id}` để cào dữ liệu.
3. Gọi lại `POST /api/crawl/sources/{id}` lần thứ hai; phần lớn bài viết sẽ báo trạng thái `unchanged`.
4. Mở `http://localhost:5173` để kiểm tra danh sách tin tức, bộ lọc chuyên mục và widget AI Chatbot.
5. Mở `http://localhost:8081` để thử nghiệm trực tiếp giao diện chat độc lập và kiểm tra tính năng trích dẫn nguồn.

### Ghi chú & Phạm vi hiện tại

* Bộ thu thập dữ liệu mặc định chạy **thủ công** qua các endpoint `POST /api/crawl`; tính năng chạy tự động theo lịch (`crawler.scheduling.enabled`) đang được tắt mặc định trong cấu hình.
* Các API lấy danh sách dạng phẳng (`GET /api/articles`, `/api/sources`, `/api/categories`) trả về toàn bộ bản ghi; chỉ endpoint `/api/articles/search` áp dụng phân trang.
* AI Chatbot hiện thực hiện truy xuất bài viết dựa trên phân tích từ khóa và chấm điểm văn bản (chưa sử dụng vector embeddings/RAG).
* Hệ thống chưa tích hợp cơ chế xác thực người dùng / phân quyền JWT.
* Các thông tin nhạy cảm (`DB_PASSWORD`, `LLM_API_KEY`) đều được quản lý qua biến môi trường và không lưu trong mã nguồn.
