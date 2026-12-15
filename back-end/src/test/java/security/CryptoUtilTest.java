package security;

import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

public class CryptoUtilTest {

    @AfterMethod
    public void resetEnvironment() {
        CryptoUtil.resetEnvironmentForTests();
    }

    @Test
    public void productionWithoutKeyFailsClosed() {
        CryptoUtil.setEnvironmentForTests("production", null);
        try {
            CryptoUtil.encrypt("access-token");
            Assert.fail("Expected encryption to fail without a production key");
        } catch (IllegalStateException error) {
            Assert.assertEquals(error.getMessage(), "Bank linking is not configured");
        }
    }

    @Test
    public void localDevelopmentWithoutKeyKeepsPlaintextFallback() {
        CryptoUtil.setEnvironmentForTests(null, null);
        Assert.assertEquals(CryptoUtil.encrypt("access-token"), "access-token");
    }

    @Test
    public void configuredKeyEncryptsAndDecrypts() {
        CryptoUtil.setEnvironmentForTests("production", "test-secret-key");
        String encrypted = CryptoUtil.encrypt("access-token");
        Assert.assertTrue(encrypted.startsWith("enc:"));
        Assert.assertEquals(CryptoUtil.decrypt(encrypted), "access-token");
    }
}
