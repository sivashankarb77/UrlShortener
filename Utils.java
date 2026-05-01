import java.net.MalformedURLException;
import java.net.URL;
import java.util.Random;

/**
 * Utils contains stateless helper methods used across the application.
 * Keeping utilities separate makes them easy to test and reuse.
 */
public class Utils {

    // Characters allowed in the short code: a-z, A-Z, 0-9
    private static final String CHARACTERS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    // Length of the generated short code
    private static final int CODE_LENGTH = 6;

    // Single Random instance (reused for efficiency)
    private static final Random RANDOM = new Random();

    /**
     * Generate a random 6-character alphanumeric short code.
     * Example output: "aB3xZ9"
     *
     * @return A random short code string
     */
    public static String generateShortCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            // Pick a random character from our allowed set
            int index = RANDOM.nextInt(CHARACTERS.length());
            sb.append(CHARACTERS.charAt(index));
        }
        return sb.toString();
    }

    /**
     * Validate that a string is a proper URL (starts with http:// or https://).
     * Uses Java's built-in URL class for basic validation.
     *
     * @param url The URL string to validate
     * @return true if valid, false otherwise
     */
    public static boolean isValidUrl(String url) {
        if (url == null || url.trim().isEmpty()) {
            return false;
        }
        try {
            // This throws MalformedURLException for bad URLs
            URL parsed = new URL(url);
            // Also ensure protocol is http or https (not file://, ftp://, etc.)
            String protocol = parsed.getProtocol();
            return protocol.equals("http") || protocol.equals("https");
        } catch (MalformedURLException e) {
            return false; // Invalid URL
        }
    }

    /**
     * Safely extract a JSON string value by field name.
     * This is a simple manual JSON parser for a single field.
     * Avoids needing any external JSON library.
     *
     * Example: extractJsonField("{\"url\":\"https://example.com\"}", "url")
     *          returns "https://example.com"
     *
     * @param json      The raw JSON string
     * @param fieldName The key to extract
     * @return The string value, or null if not found
     */
    public static String extractJsonField(String json, String fieldName) {
        if (json == null || fieldName == null) return null;

        // Build the search pattern: "fieldName":"
        String searchKey = "\"" + fieldName + "\"";
        int keyIndex = json.indexOf(searchKey);
        if (keyIndex == -1) return null;

        // Move past the key and find the colon
        int colonIndex = json.indexOf(":", keyIndex + searchKey.length());
        if (colonIndex == -1) return null;

        // Move past whitespace after the colon
        int valueStart = colonIndex + 1;
        while (valueStart < json.length() && Character.isWhitespace(json.charAt(valueStart))) {
            valueStart++;
        }

        // Determine if the value is a string (starts with ") or number/boolean
        if (valueStart < json.length() && json.charAt(valueStart) == '"') {
            // String value: find the closing quote
            int valueEnd = json.indexOf("\"", valueStart + 1);
            if (valueEnd == -1) return null;
            return json.substring(valueStart + 1, valueEnd);
        } else {
            // Numeric or boolean value: read until comma, }, or end
            int valueEnd = valueStart;
            while (valueEnd < json.length()
                    && json.charAt(valueEnd) != ','
                    && json.charAt(valueEnd) != '}'
                    && !Character.isWhitespace(json.charAt(valueEnd))) {
                valueEnd++;
            }
            return json.substring(valueStart, valueEnd).trim();
        }
    }

    /**
     * Build a simple JSON response string.
     * Used to return consistent JSON without an external library.
     *
     * Example: buildJsonResponse("shortUrl", "http://localhost:8000/abc123")
     *
     * @param key   The JSON key
     * @param value The JSON value
     * @return A JSON string like {"key":"value"}
     */
    public static String buildJsonResponse(String key, String value) {
        return "{\"" + key + "\":\"" + value + "\"}";
    }
}
