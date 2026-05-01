import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;

/**
 * Main.java — Entry point for the URL Shortener backend.
 *
 * Uses Java's built-in HttpServer (com.sun.net.httpserver) so there are
 * ZERO external dependencies. Everything compiles with plain `javac`.
 *
 * Routes registered:
 *   POST /shorten          → shorten a URL
 *   GET  /stats/{code}     → view click stats for a short URL
 *   GET  /{code}           → redirect to original URL
 *
 * The order of context registration matters: more-specific paths first.
 */
public class Main {

    // Server port — change this if 8000 is already in use on your machine
    private static final int PORT = 8000;

    // Base URL used when returning the short URL to the client
    private static final String BASE_URL = "http://localhost:" + PORT + "/";

    // Shared storage — one instance used by all handlers
    private static final UrlStore store = new UrlStore();

    // Formatter for displaying dates in JSON responses
    static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void main(String[] args) throws IOException {

        // Create the server, binding it to PORT on all interfaces (0.0.0.0)
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);

        // Register route handlers
        // IMPORTANT: /stats/ must be registered before / to avoid the catch-all intercepting it
        server.createContext("/shorten", new ShortenHandler());
        server.createContext("/stats/", new StatsHandler());
        server.createContext("/", new RedirectHandler());

        // Use the default executor (creates a thread per request)
        server.setExecutor(null);

        server.start();
        System.out.println("✅ URL Shortener running at http://localhost:" + PORT);
        System.out.println("   POST /shorten         — create a short URL");
        System.out.println("   GET  /{code}          — redirect");
        System.out.println("   GET  /stats/{code}    — view click stats");
    }

    // =========================================================================
    // Handler 1: POST /shorten
    // =========================================================================

    /**
     * ShortenHandler processes requests to create a new short URL.
     *
     * Expected request body (JSON):
     *   { "url": "https://example.com", "expiryMinutes": 60 }
     *
     * The "expiryMinutes" field is optional. Omit it or set to 0 for no expiry.
     */
    static class ShortenHandler implements HttpHandler {

        @Override
        public void handle(HttpExchange exchange) throws IOException {

            // Only allow POST method
            if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
                sendResponse(exchange, 405, "{\"error\":\"Method Not Allowed. Use POST.\"}");
                return;
            }

            // Read the request body
            String body = readBody(exchange);

            // Extract the "url" field from the JSON body
            String longUrl = Utils.extractJsonField(body, "url");

            // Validate: URL must be present and valid
            if (longUrl == null || !Utils.isValidUrl(longUrl)) {
                sendResponse(exchange, 400,
                        "{\"error\":\"Invalid or missing URL. Must start with http:// or https://\"}");
                return;
            }

            // Extract "expiryMinutes" (optional field — defaults to 0 = no expiry)
            int expiryMinutes = 0;
            String expiryStr = Utils.extractJsonField(body, "expiryMinutes");
            if (expiryStr != null) {
                try {
                    expiryMinutes = Integer.parseInt(expiryStr);
                    if (expiryMinutes < 0) expiryMinutes = 0; // Negative makes no sense
                } catch (NumberFormatException e) {
                    sendResponse(exchange, 400, "{\"error\":\"expiryMinutes must be a number\"}");
                    return;
                }
            }

            // Generate a unique short code (retry if collision occurs)
            String shortCode;
            int attempts = 0;
            do {
                shortCode = Utils.generateShortCode();
                attempts++;
                // Safety valve: after 10 attempts, something is very wrong
                if (attempts > 10) {
                    sendResponse(exchange, 500, "{\"error\":\"Could not generate unique code. Try again.\"}");
                    return;
                }
            } while (store.exists(shortCode));

            // Store the URL data
            UrlData urlData = new UrlData(longUrl, expiryMinutes);
            store.save(shortCode, urlData);

            // Build and return the response
            String shortUrl = BASE_URL + shortCode;
            String responseJson = "{\"shortUrl\":\"" + shortUrl + "\"}";

            System.out.println("✂️  Shortened: " + longUrl + " → " + shortUrl);
            sendResponse(exchange, 200, responseJson);
        }
    }

    // =========================================================================
    // Handler 2: GET /{shortCode}  — Redirect
    // =========================================================================

    /**
     * RedirectHandler looks up the short code and performs an HTTP 302 redirect.
     * Also increments the click counter on every valid visit.
     */
    static class RedirectHandler implements HttpHandler {

        @Override
        public void handle(HttpExchange exchange) throws IOException {

            // Only allow GET method
            if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
                sendResponse(exchange, 405, "{\"error\":\"Method Not Allowed. Use GET.\"}");
                return;
            }

            // Extract the short code from the path
            // exchange.getRequestURI().getPath() gives us e.g. "/abc123"
            String path = exchange.getRequestURI().getPath();
            String shortCode = path.substring(1); // Remove leading "/"

            // Reject empty or root path
            if (shortCode.isEmpty() || shortCode.equals("/")) {
                sendResponse(exchange, 400, "{\"error\":\"No short code provided.\"}");
                return;
            }

            // Look up the short code in storage
            UrlData urlData = store.find(shortCode);

            if (urlData == null) {
                sendResponse(exchange, 404,
                        "{\"error\":\"Short URL not found: " + shortCode + "\"}");
                return;
            }

            // Check if the URL has expired
            if (urlData.isExpired()) {
                sendResponse(exchange, 410,
                        "{\"error\":\"This short URL has expired.\"}");
                return;
            }

            // Increment click count before redirecting
            urlData.incrementClicks();

            // Send HTTP 302 redirect
            exchange.getResponseHeaders().set("Location", urlData.getOriginalUrl());
            exchange.sendResponseHeaders(302, -1); // -1 means no body for redirects
            exchange.getResponseBody().close();

            System.out.println("➡️  Redirect: /" + shortCode + " → " + urlData.getOriginalUrl()
                    + " (clicks: " + urlData.getClickCount() + ")");
        }
    }

    // =========================================================================
    // Handler 3: GET /stats/{shortCode}
    // =========================================================================

    /**
     * StatsHandler returns metadata and click statistics for a given short URL.
     *
     * Response JSON example:
     * {
     *   "originalUrl": "https://example.com",
     *   "clicks": 5,
     *   "createdAt": "2024-01-15 10:30:00",
     *   "expiresAt": "2024-01-15 11:30:00",
     *   "expired": false
     * }
     */
    static class StatsHandler implements HttpHandler {

        @Override
        public void handle(HttpExchange exchange) throws IOException {

            if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
                sendResponse(exchange, 405, "{\"error\":\"Method Not Allowed. Use GET.\"}");
                return;
            }

            // Path will be "/stats/abc123" — extract just "abc123"
            String path = exchange.getRequestURI().getPath();
            // Remove the "/stats/" prefix (length 7)
            String shortCode = path.substring(7);

            if (shortCode.isEmpty()) {
                sendResponse(exchange, 400, "{\"error\":\"No short code provided.\"}");
                return;
            }

            // Look up the code
            UrlData urlData = store.find(shortCode);

            if (urlData == null) {
                sendResponse(exchange, 404,
                        "{\"error\":\"Short URL not found: " + shortCode + "\"}");
                return;
            }

            // Format expiry time (handle null = never expires)
            String expiresAtStr = urlData.getExpiresAt() != null
                    ? urlData.getExpiresAt().format(FORMATTER)
                    : "Never";

            // Build a multi-field JSON response manually
            String json = "{"
                    + "\"shortCode\":\"" + shortCode + "\","
                    + "\"originalUrl\":\"" + urlData.getOriginalUrl() + "\","
                    + "\"clicks\":" + urlData.getClickCount() + ","
                    + "\"createdAt\":\"" + urlData.getCreatedAt().format(FORMATTER) + "\","
                    + "\"expiresAt\":\"" + expiresAtStr + "\","
                    + "\"expired\":" + urlData.isExpired()
                    + "}";

            sendResponse(exchange, 200, json);
        }
    }

    // =========================================================================
    // Shared utility methods used by all handlers
    // =========================================================================

    /**
     * Read the entire HTTP request body as a UTF-8 string.
     *
     * @param exchange The current HTTP exchange
     * @return The body as a String
     */
    private static String readBody(HttpExchange exchange) throws IOException {
        InputStream inputStream = exchange.getRequestBody();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();

        byte[] chunk = new byte[1024];
        int bytesRead;
        while ((bytesRead = inputStream.read(chunk)) != -1) {
            buffer.write(chunk, 0, bytesRead);
        }

        return buffer.toString(StandardCharsets.UTF_8.name());
    }

    /**
     * Send an HTTP response with the given status code and JSON body.
     * Always sets Content-Type to application/json.
     *
     * @param exchange   The current HTTP exchange
     * @param statusCode HTTP status code (200, 302, 400, 404, etc.)
     * @param body       The response body string
     */
    static void sendResponse(HttpExchange exchange, int statusCode, String body) throws IOException {
        byte[] responseBytes = body.getBytes(StandardCharsets.UTF_8);

        // Set response headers
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");

        // Send headers and status code
        exchange.sendResponseHeaders(statusCode, responseBytes.length);

        // Write the body
        OutputStream outputStream = exchange.getResponseBody();
        outputStream.write(responseBytes);
        outputStream.close();
    }
}
