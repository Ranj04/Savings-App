package server;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.testng.Assert;
import org.testng.annotations.Test;

public class ServerBodyReaderTest {

    @Test
    public void readsUtf8BodyUnderCap() throws Exception {
        byte[] bytes = "hello €".getBytes(StandardCharsets.UTF_8);
        Assert.assertEquals(Server.readRequestBody(new ByteArrayInputStream(bytes), bytes.length), "hello €");
    }

    @Test
    public void rejectsOversizedContentLengthBeforeReading() {
        try {
            Server.readRequestBody(new ByteArrayInputStream(new byte[0]), Server.MAX_BODY_BYTES + 1L);
            Assert.fail("Expected oversized body to be rejected");
        } catch (Server.RequestBodyTooLargeException expected) {
            // expected
        } catch (Exception unexpected) {
            Assert.fail("Wrong exception", unexpected);
        }
    }

    @Test
    public void rejectsOversizedUnknownLengthBody() {
        byte[] bytes = new byte[Server.MAX_BODY_BYTES + 1];
        try {
            Server.readRequestBody(new ByteArrayInputStream(bytes), -1);
            Assert.fail("Expected oversized body to be rejected");
        } catch (Server.RequestBodyTooLargeException expected) {
            // expected
        } catch (Exception unexpected) {
            Assert.fail("Wrong exception", unexpected);
        }
    }
}
