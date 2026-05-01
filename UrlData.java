import java.time.LocalDateTime;

/**
 * UrlData holds all information about a shortened URL.
 * This is our "model" class - think of it as a row in a database table.
 * Later, you can replace HashMap storage with a real DB by mapping this class to a table.
 */
public class UrlData {

    private String originalUrl;       // The long URL the user wants to shorten
    private LocalDateTime createdAt;  // When the short URL was created
    private LocalDateTime expiresAt;  // When it expires (null = never expires)
    private int clickCount;           // How many times this short URL was visited

    /**
     * Constructor: called when a new short URL is created.
     *
     * @param originalUrl   The original long URL
     * @param expiryMinutes How many minutes until expiry (0 or negative = no expiry)
     */
    public UrlData(String originalUrl, int expiryMinutes) {
        this.originalUrl = originalUrl;
        this.createdAt = LocalDateTime.now();
        this.clickCount = 0;

        // Set expiry only if a positive value was given
        if (expiryMinutes > 0) {
            this.expiresAt = this.createdAt.plusMinutes(expiryMinutes);
        } else {
            this.expiresAt = null; // null means "never expires"
        }
    }

    // ---- Getters ----

    public String getOriginalUrl() {
        return originalUrl;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public int getClickCount() {
        return clickCount;
    }

    // ---- Business Logic ----

    /**
     * Increment click count each time the short URL is visited.
     */
    public void incrementClicks() {
        this.clickCount++;
    }

    /**
     * Check whether this short URL has expired.
     * If expiresAt is null, it never expires → return false.
     *
     * @return true if the URL has expired, false otherwise
     */
    public boolean isExpired() {
        if (expiresAt == null) {
            return false; // No expiry set → never expires
        }
        return LocalDateTime.now().isAfter(expiresAt);
    }
}
