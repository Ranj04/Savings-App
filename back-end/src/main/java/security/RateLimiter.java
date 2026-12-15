package security;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;

/** Small in-memory fixed-window limiter for authentication endpoints. */
public final class RateLimiter {

    private static final long LOGIN_WINDOW_MILLIS = 15 * 60 * 1000L;
    private static final long REGISTER_WINDOW_MILLIS = 60 * 60 * 1000L;
    // Above this many tracked keys, expired windows are swept so arbitrary
    // usernames or IPs can't grow the maps without bound.
    static final int PRUNE_THRESHOLD = 10_000;

    private static final ConcurrentHashMap<String, Window> LOGIN_IP = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Window> LOGIN_USER_FAILURES = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Window> REGISTER_IP = new ConcurrentHashMap<>();
    private static volatile Clock clock = Clock.systemUTC();

    private RateLimiter() {
    }

    public static boolean allowLoginAttemptForIp(String ip) {
        return incrementAndCheck(LOGIN_IP, normalize(ip), 30, LOGIN_WINDOW_MILLIS);
    }

    public static boolean allowLoginForUser(String userName) {
        return currentCount(LOGIN_USER_FAILURES, normalize(userName), LOGIN_WINDOW_MILLIS) < 10;
    }

    public static void recordLoginFailure(String userName) {
        incrementAndCheck(LOGIN_USER_FAILURES, normalize(userName), 10, LOGIN_WINDOW_MILLIS);
    }

    public static void recordLoginSuccess(String userName) {
        LOGIN_USER_FAILURES.remove(normalize(userName));
    }

    public static boolean allowRegistration(String ip) {
        return incrementAndCheck(REGISTER_IP, normalize(ip), 10, REGISTER_WINDOW_MILLIS);
    }

    public static void resetForTests() {
        LOGIN_IP.clear();
        LOGIN_USER_FAILURES.clear();
        REGISTER_IP.clear();
        clock = Clock.systemUTC();
    }

    static void setClockForTests(Clock testClock) {
        clock = testClock;
    }

    private static boolean incrementAndCheck(ConcurrentHashMap<String, Window> map, String key,
                                             int limit, long windowMillis) {
        long now = clock.millis();
        if (map.size() > PRUNE_THRESHOLD) {
            map.values().removeIf(w -> now - w.startedAt >= windowMillis);
        }
        Window value = map.compute(key, (ignored, existing) -> {
            if (existing == null || now - existing.startedAt >= windowMillis) {
                return new Window(now, 1);
            }
            return new Window(existing.startedAt, existing.count + 1);
        });
        return value.count <= limit;
    }

    private static int currentCount(ConcurrentHashMap<String, Window> map, String key, long windowMillis) {
        long now = clock.millis();
        Window value = map.computeIfPresent(key, (ignored, existing) ->
                now - existing.startedAt >= windowMillis ? null : existing);
        return value == null ? 0 : value.count;
    }

    static int trackedKeysForTests() {
        return LOGIN_IP.size() + LOGIN_USER_FAILURES.size() + REGISTER_IP.size();
    }

    private static String normalize(String value) {
        return value == null ? "unknown" : value.trim().toLowerCase();
    }

    private record Window(long startedAt, int count) {
    }
}
