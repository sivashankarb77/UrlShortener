# URL Shortener — Java Backend

A simple, zero-dependency URL shortener built with Java's built-in HTTP server.
No frameworks, no external libraries — just plain Java.

---

## Project Structure

```
UrlShortener/
├── Main.java       → HTTP server, route handlers (ShortenHandler, RedirectHandler, StatsHandler)
├── UrlStore.java   → In-memory storage layer (HashMap); swap this for DB later
├── UrlData.java    → Data model: originalUrl, createdAt, expiresAt, clickCount
├── Utils.java      → Helpers: generateShortCode(), isValidUrl(), extractJsonField()
└── README.md       → This file
```

---

## Requirements

- Java JDK 8 or higher
- No Maven, no Gradle, no external libraries needed

---

## Compile & Run

**Step 1 — Compile all Java files:**
```bash
cd UrlShortener
javac *.java
```

**Step 2 — Run the server:**
```bash
java Main
```

You should see:
```
✅ URL Shortener running at http://localhost:8000
   POST /shorten         — create a short URL
   GET  /{code}          — redirect
   GET  /stats/{code}    — view click stats
```

Press `Ctrl+C` to stop the server.

---

## API Reference

### 1. Shorten a URL

**Request:**
```bash
curl -X POST http://localhost:8000/shorten \
  -H "Content-Type: application/json" \
  -d '{"url": "https://www.google.com"}'
```

**With expiry (60 minutes):**
```bash
curl -X POST http://localhost:8000/shorten \
  -H "Content-Type: application/json" \
  -d '{"url": "https://www.github.com", "expiryMinutes": 60}'
```

**Response:**
```json
{"shortUrl":"http://localhost:8000/aB3xZ9"}
```

---

### 2. Redirect via Short URL

Open in browser:
```
http://localhost:8000/aB3xZ9
```

Or via curl (follow redirect):
```bash
curl -L http://localhost:8000/aB3xZ9
```

Without `-L` (see the 302 header):
```bash
curl -v http://localhost:8000/aB3xZ9
```

---

### 3. View Stats for a Short URL

```bash
curl http://localhost:8000/stats/aB3xZ9
```

**Response:**
```json
{
  "shortCode": "aB3xZ9",
  "originalUrl": "https://www.google.com",
  "clicks": 3,
  "createdAt": "2024-06-15 10:30:00",
  "expiresAt": "2024-06-15 11:30:00",
  "expired": false
}
```

---

## Error Cases

| Scenario              | HTTP Status | Response                                   |
|-----------------------|-------------|---------------------------------------------|
| Invalid/missing URL   | 400         | `{"error":"Invalid or missing URL..."}`     |
| Short code not found  | 404         | `{"error":"Short URL not found: xyz"}`      |
| Link has expired      | 410         | `{"error":"This short URL has expired."}`   |
| Wrong HTTP method     | 405         | `{"error":"Method Not Allowed..."}`         |

---

## How It Works

1. **POST /shorten** — validates the URL, generates a random 6-char code (e.g., `aB3xZ9`), stores it in a `HashMap`, returns the short URL.
2. **GET /{code}** — looks up the code, checks expiry, increments click count, then sends HTTP `302 Found` to redirect.
3. **GET /stats/{code}** — returns stored metadata and click count as JSON.

---

## How to Add a Real Database Later

The `UrlStore` class is the only place that touches storage. To use a database:

1. Add JDBC driver to your classpath
2. Replace `HashMap` operations in `UrlStore` with SQL queries:
   - `save()` → `INSERT INTO urls ...`
   - `find()` → `SELECT * FROM urls WHERE short_code = ?`
   - `exists()` → `SELECT COUNT(*) FROM urls WHERE short_code = ?`
3. No changes needed in `Main.java`, `UrlData.java`, or `Utils.java`

---

## Notes

- Data is lost when the server restarts (in-memory storage).
- Short codes are 6 random characters from `[a-zA-Z0-9]` — ~56 billion combinations.
- Collision detection retries up to 10 times automatically.
