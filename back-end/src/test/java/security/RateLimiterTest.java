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
    public void clientIpUsesFirstForwardedAddress() {
        ParsedRequest request = new ParsedRequest();
        request.setRemoteAddress("10.0.0.4");
        request.setHeaderValue("x-forwarded-for", "203.0.113.8, 10.0.0.3");
        Assert.assertEquals(request.getClientIp(), "203.0.113.8");
    }
}
