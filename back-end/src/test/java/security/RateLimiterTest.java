package security;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import request.ParsedRequest;

public class RateLimiterTest {

    @BeforeMethod
    public void setUp() {
        RateLimiter.resetForTests();
        RateLimiter.setClockForTests(Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));
    }

    @AfterMethod
    public void tearDown() {
        RateLimiter.resetForTests();
    }

    @Test
    public void limitsFailedLoginsByUsernameAndResetsOnSuccess() {
        for (int i = 0; i < 10; i++) {
            Assert.assertTrue(RateLimiter.allowLoginForUser("Alice"));
            RateLimiter.recordLoginFailure("Alice");
        }
        Assert.assertFalse(RateLimiter.allowLoginForUser("alice"));
        RateLimiter.recordLoginSuccess("alice");
        Assert.assertTrue(RateLimiter.allowLoginForUser("alice"));
    }

    @Test
    public void limitsLoginAttemptsByIp() {
        for (int i = 0; i < 30; i++) Assert.assertTrue(RateLimiter.allowLoginAttemptForIp("1.2.3.4"));
        Assert.assertFalse(RateLimiter.allowLoginAttemptForIp("1.2.3.4"));
        Assert.assertTrue(RateLimiter.allowLoginAttemptForIp("5.6.7.8"));
    }

    @Test
    public void limitsRegistrationAndExpiresFixedWindow() {
        for (int i = 0; i < 10; i++) Assert.assertTrue(RateLimiter.allowRegistration("1.2.3.4"));
        Assert.assertFalse(RateLimiter.allowRegistration("1.2.3.4"));
        RateLimiter.setClockForTests(Clock.fixed(Instant.parse("2026-01-01T01:00:01Z"), ZoneOffset.UTC));
        Assert.assertTrue(RateLimiter.allowRegistration("1.2.3.4"));
    }

    @Test
    public void clientIpUsesProxyAppendedForwardedAddress() {
        ParsedRequest request = new ParsedRequest();
        request.setRemoteAddress("10.0.0.4");
        // A client-supplied (forged) entry comes first; the proxy appends the real address.
        request.setHeaderValue("x-forwarded-for", "198.51.100.1, 203.0.113.8");
        Assert.assertEquals(request.getClientIp(), "203.0.113.8");
    }

    @Test
    public void clientIpFallsBackToRemoteAddress() {
        ParsedRequest request = new ParsedRequest();
        request.setRemoteAddress("10.0.0.4");
        Assert.assertEquals(request.getClientIp(), "10.0.0.4");
    }

    @Test
    public void expiredWindowsArePrunedOnceTheMapIsLarge() {
        for (int i = 0; i <= RateLimiter.PRUNE_THRESHOLD; i++) {
            RateLimiter.allowRegistration("10.0." + (i / 256) + "." + (i % 256));
        }
        RateLimiter.setClockForTests(Clock.fixed(Instant.parse("2026-01-01T02:00:00Z"), ZoneOffset.UTC));
        RateLimiter.allowRegistration("192.0.2.1");
        Assert.assertEquals(RateLimiter.trackedKeysForTests(), 1);
    }
}
