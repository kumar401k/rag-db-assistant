# RAG Database Assistant — Spring Boot + Gradle

A **Retrieval-Augmented Generation (RAG)** application that lets you query an H2 database using plain English. 
Claude converts your question into SQL, executes it, and returns the result set.

---

## Architecture

```
User English Question
        │
        ▼
┌───────────────────────────────────────────────────────┐
│                  RAG Pipeline                         │
│                                                       │
│  1. RETRIEVE  ─── SchemaContextService                │
│     Introspects live DB schema (tables, columns,      │
│     FK relationships, row counts, sample data)        │
│                                                       │
│  2. AUGMENT   ─── ClaudeService                       │
│     Injects schema context into Claude system prompt  │
│                                                       │
│  3. GENERATE  ─── Claude API (claude-opus-4-6)        │
│     Produces SQL query + plain-English explanation    │
│                                                       │
│  4. EXECUTE   ─── SqlExecutionService                 │
│     Runs the SQL safely against H2 (SELECT only)      │
│                                                       │
│  5. RESPOND   ─── QueryController                     │
│     Returns JSON with SQL, explanation, result rows   │
└───────────────────────────────────────────────────────┘
        │
        ▼
  JSON Response (SQL + Explanation + Result Rows)
```

---

## Database Schema

The included H2 database is seeded with a sample **e-commerce dataset**:

| Table         | Rows | Description                         |
|---------------|------|-------------------------------------|
| `categories`  | 5    | Product categories                  |
| `products`    | 15   | Products with price, brand, stock   |
| `customers`   | 10   | Customers from various countries    |
| `orders`      | 15   | Orders with statuses and amounts    |
| `order_items` | 33   | Line items linking orders/products  |

---

## Prerequisites

- **Java 21+**
- **Anthropic API key** — get one at https://console.anthropic.com

---

## Quick Start

### 1. Set your API key

**Option A — Environment variable (recommended):**
```bash
export ANTHROPIC_API_KEY=sk-ant-your-key-here
```

**Option B — Edit `application.properties`:**
```properties
anthropic.api.key=sk-ant-your-key-here
```

### 2. Run the application

```bash
# macOS / Linux
chmod +x gradlew
./gradlew bootRun

# Windows
gradlew.bat bootRun
```

The app starts on **http://localhost:8080**

---

## API Endpoints

### `POST /api/query` — Ask a question in English

```bash
curl -X POST http://localhost:8080/api/query \
  -H "Content-Type: application/json" \
  -d '{"query": "Show me the top 5 customers by total spending"}'
```

**Request body:**
```json
{
  "query": "Show me the top 5 customers by total spending",
  "maxRows": 50
}
```

**Response:**
```json
{
  "originalQuery": "Show me the top 5 customers by total spending",
  "generatedSql": "SELECT c.first_name, c.last_name, SUM(o.total_amount) AS total_spent FROM customers c JOIN orders o ON o.customer_id = c.id GROUP BY c.id, c.first_name, c.last_name ORDER BY total_spent DESC LIMIT 5",
  "explanation": "This query joins customers with their orders, sums the total_amount per customer, and returns the top 5 by spending in descending order.",
  "columns": ["FIRST_NAME", "LAST_NAME", "TOTAL_SPENT"],
  "rows": [
    {"FIRST_NAME": "Alice", "LAST_NAME": "Johnson", "TOTAL_SPENT": 1849.94},
    ...
  ],
  "rowCount": 5,
  "executionTimeMs": 12,
  "error": null
}
```

### `GET /api/schema` — View the schema context fed to Claude

```bash
curl http://localhost:8080/api/schema
```

### `GET /api/examples` — Sample questions to try

```bash
curl http://localhost:8080/api/examples
```

### `GET /api/health` — Health check

```bash
curl http://localhost:8080/api/health
```

### `POST /api/schema/refresh` — Refresh schema cache

```bash
curl -X POST http://localhost:8080/api/schema/refresh
```

---

## Sample Questions

```
"Show me all customers from the USA"
"What are the top 5 best-selling products by quantity?"
"List all orders that are currently being processed"
"Which customer has spent the most money in total?"
"Show me all electronics products under $200"
"How many orders were placed each month in 2024?"
"What is the average order value by country?"
"List products that are low on stock (less than 50 units)"
"Show me all orders placed by Alice Johnson"
"Which categories have the most products?"
```

---

## H2 Console

Browse the live database at: **http://localhost:8080/h2-console**

| Field    | Value                                                      |
|----------|------------------------------------------------------------|
| JDBC URL | `jdbc:h2:mem:ragdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE` |
| Username | `sa`                                                       |
| Password | *(leave blank)*                                            |

---

## Project Structure

```
src/
├── main/
│   ├── java/com/rag/assistant/
│   │   ├── RagDbAssistantApplication.java   # Entry point
│   │   ├── config/
│   │   │   ├── AnthropicConfig.java         # API key + model config
│   │   │   └── WebConfig.java               # RestTemplate bean
│   │   ├── controller/
│   │   │   ├── QueryController.java         # REST endpoints
│   │   │   └── GlobalExceptionHandler.java  # Error handling
│   │   ├── model/
│   │   │   ├── Category.java                # JPA entity
│   │   │   ├── Product.java                 # JPA entity
│   │   │   ├── Customer.java                # JPA entity
│   │   │   ├── Order.java                   # JPA entity
│   │   │   ├── OrderItem.java               # JPA entity
│   │   │   ├── QueryRequest.java            # API request DTO
│   │   │   ├── QueryResponse.java           # API response DTO
│   │   │   ├── AnthropicRequest.java        # Claude API request
│   │   │   └── AnthropicResponse.java       # Claude API response
│   │   └── service/
│   │       ├── SchemaContextService.java    # RAG: DB schema retrieval
│   │       ├── ClaudeService.java           # RAG: LLM augmentation
│   │       ├── SqlExecutionService.java     # Safe SQL execution
│   │       └── RagQueryService.java         # RAG orchestrator
│   └── resources/
│       ├── application.properties           # Config
│       └── data.sql                         # Seed data
└── test/
    └── java/com/rag/assistant/
        └── RagDbAssistantApplicationTests.java
```

---

## Running Tests

```bash
./gradlew test
```

---

## Connecting Your Own Database

To use a different database (PostgreSQL, MySQL, etc.):

1. Add the JDBC driver to `build.gradle`
2. Update `application.properties` with your connection URL
3. Replace `data.sql` with your own schema + seed data
4. Update `SchemaContextService` if needed (most JDBC metadata calls are standard)

---

## Security

- Only `SELECT` queries are permitted — write operations are blocked at service level
- Schema introspection uses read-only JDBC metadata API
- API key is read from environment variable (never hard-code in source)
