package auth;

import com.mongodb.client.MongoCollection;
import dao.AuthDao;
import handler.LogoutHandler;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.testng.Assert;
import org.testng.annotations.Test;
import request.ParsedRequest;
import security.TokenUtil;

public class LogoutHandlerTest {

    @Test(singleThreaded = true)
    public void revokesHashedCookieToken() {
        MongoCollection collection = Mockito.mock(MongoCollection.class);
        AuthDao.getInstance(collection);
        ParsedRequest request = new ParsedRequest();
        request.setCookieValue("auth", "raw-cookie-token");

        var response = new LogoutHandler().handleRequest(request).build();

        Assert.assertEquals(response.status, "200 OK");
        ArgumentCaptor<Bson> filter = ArgumentCaptor.forClass(Bson.class);
        Mockito.verify(collection).deleteMany(filter.capture());
        Assert.assertEquals(((Document) filter.getValue()).getString("hash"),
                TokenUtil.hashToken("raw-cookie-token"));
    }
}
