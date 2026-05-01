import java.util.HashMap;
import java.util.Map;

/**
 * UrlStore acts as our "data access layer" (DAL).
 *
 * It currently uses an in-memory HashMap, but is designed so that
 * swapping it for a real database (e.g., MySQL, PostgreSQL, SQLite)
 * later only requires changes inside this class — the rest of the app stays the same.
 *
 * Think of this class as a simple repository pattern.
 */
public class UrlStore {

    // HashMap<shortCode, UrlData>
    // Key   = the 6-character short code (e.g., "abc123")
    // Value = all metadata for that short URL
    private final Map<String, UrlData> store = new HashMap<>();

    /**
     * Save a new short URL entry.
     *
     * @param shortCode The generated 6-char code
     * @param data      The UrlData object with all URL info
     */
    public void save(String shortCode, UrlData data) {
        store.put(shortCode, data);
    }

    /**
     * Look up a short code and return its data.
     *
     * @param shortCode The 6-char code to look up
     * @return UrlData if found, or null if the code doesn't exist
     */
    public UrlData find(String shortCode) {
        return store.get(shortCode); // returns null automatically if not found
    }

    /**
     * Check whether a short code already exists in the store.
     * Used during code generation to avoid collisions.
     *
     * @param shortCode The code to check
     * @return true if already in use
     */
    public boolean exists(String shortCode) {
        return store.containsKey(shortCode);
    }

    /**
     * Delete a short URL entry. (Not exposed via API currently, but useful for future use.)
     *
     * @param shortCode The code to delete
     */
    public void delete(String shortCode) {
        store.remove(shortCode);
    }
}
