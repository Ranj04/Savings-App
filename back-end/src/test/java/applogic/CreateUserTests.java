package applogic;

import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import dao.AuthDao;
import dao.UserDao;
import dto.UserDto;
import handler.GsonTool;
import handler.HandlerFactory;
import handler.StatusCodes;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.testng.Assert;
import org.testng.annotations.Test;
import request.ParsedRequest;
import security.PasswordUtil;
import security.RateLimiter;
import security.TokenUtil;

public class CreateUserTests {

  @Test(singleThreaded = true)
  public void createUserTest() {
    RateLimiter.resetForTests();
    FindIterable findIterable = Mockito.mock(FindIterable.class);

    MongoCollection mockCollection = Mockito.mock(MongoCollection.class);
    MongoCollection mockAuthCollection = Mockito.mock(MongoCollection.class);

    UserDao userDao = UserDao.getInstance(mockCollection);
    AuthDao authDao = AuthDao.getInstance(mockAuthCollection);
    List<Document> returnList = new ArrayList<>();
    Mockito.doReturn(returnList).when(findIterable).into(Mockito.any());

    Mockito.doReturn(findIterable).when(mockCollection).find((Bson) Mockito.any());

    ArgumentCaptor<Document> argument = ArgumentCaptor.forClass(Document.class);

    ParsedRequest parsedRequest = new ParsedRequest();
    parsedRequest.setPath("/createUser");
    String userName = "user_" + System.nanoTime();
    String password = "valid-password";
    parsedRequest.setBody("{\"userName\":\"" + userName + "\",\"password\":\"" + password + "\"}");
    var handler = HandlerFactory.getHandler(parsedRequest);
    var builder = handler.handleRequest(parsedRequest);
    var res = builder.build();
    Assert.assertEquals(res.status, "201 Created");
    Mockito.verify(mockCollection).find(argument.capture());
    Assert.assertEquals(argument.getAllValues().size(), 1);
    Assert.assertEquals(argument.getAllValues().get(0).get("userName"), userName);

    ArgumentCaptor<Document> findCaptor = ArgumentCaptor.forClass(Document.class);
    Mockito.verify(mockCollection).insertOne(findCaptor.capture());
    Assert.assertEquals(findCaptor.getAllValues().size(), 1);
    Assert.assertEquals(findCaptor.getAllValues().get(0).get("userName"), userName);
    // Password must be stored as a salted hash, never plaintext or a bare SHA-256.
    String storedHash = findCaptor.getAllValues().get(0).getString("password");
    Assert.assertNotEquals(storedHash, password);
    Assert.assertTrue(PasswordUtil.verify(password, storedHash));
    Assert.assertFalse(PasswordUtil.isLegacyHash(storedHash));
    // Account creation auto-logs-in, so it issues a session cookie.
    Assert.assertTrue(res.headers.containsKey("Set-Cookie"));
    String rawToken = res.headers.get("Set-Cookie").split("=", 2)[1].split(";", 2)[0];
    ArgumentCaptor<Document> authCaptor = ArgumentCaptor.forClass(Document.class);
    Mockito.verify(mockAuthCollection).insertOne(authCaptor.capture());
    Assert.assertEquals(authCaptor.getValue().getString("hash"), TokenUtil.hashToken(rawToken));
    Assert.assertNotEquals(authCaptor.getValue().getString("hash"), rawToken);
  }

  @Test(singleThreaded = true)
  public void ignoresMassAssignedUserFields() {
    RateLimiter.resetForTests();
    FindIterable findIterable = Mockito.mock(FindIterable.class);
    MongoCollection mockCollection = Mockito.mock(MongoCollection.class);
    MongoCollection mockAuthCollection = Mockito.mock(MongoCollection.class);
    UserDao.getInstance(mockCollection);
    AuthDao.getInstance(mockAuthCollection);
    Mockito.doReturn(new ArrayList<>()).when(findIterable).into(Mockito.any());
    Mockito.doReturn(findIterable).when(mockCollection).find((Bson) Mockito.any());

    ParsedRequest request = new ParsedRequest();
    request.setPath("/createUser");
    request.setBody("{\"username\":\" safe_user \",\"password\":\"password123\"," +
        "\"balance\":999,\"debt\":400,\"interest\":9,\"uniqueId\":\"client\",\"_id\":\"client\"}");

    Assert.assertEquals(HandlerFactory.getHandler(request).handleRequest(request).build().status, "201 Created");
    ArgumentCaptor<Document> stored = ArgumentCaptor.forClass(Document.class);
    Mockito.verify(mockCollection).insertOne(stored.capture());
    Assert.assertEquals(stored.getValue().getString("userName"), "safe_user");
    Assert.assertEquals(stored.getValue().getDouble("balance"), 0.0);
    Assert.assertEquals(stored.getValue().getDouble("debt"), 0.0);
    Assert.assertEquals(stored.getValue().getDouble("interest"), 1.1);
    Assert.assertFalse(stored.getValue().containsKey("_id"));
    Assert.assertFalse(stored.getValue().containsKey("uniqueId"));
  }

  @Test(singleThreaded = true)
  public void validatesUsernameAndPassword() {
    RateLimiter.resetForTests();
    FindIterable findIterable = Mockito.mock(FindIterable.class);
    MongoCollection mockCollection = Mockito.mock(MongoCollection.class);
    MongoCollection mockAuthCollection = Mockito.mock(MongoCollection.class);
    UserDao.getInstance(mockCollection);
    AuthDao.getInstance(mockAuthCollection);
    Mockito.doReturn(new ArrayList<>()).when(findIterable).into(Mockito.any());
    Mockito.doReturn(findIterable).when(mockCollection).find((Bson) Mockito.any());

    ParsedRequest invalidName = new ParsedRequest();
    invalidName.setBody("{\"userName\":\"bad name\",\"password\":\"password123\"}");
    var nameResponse = new handler.CreateUserHandler().handleRequest(invalidName).build();
    Assert.assertEquals(nameResponse.status, StatusCodes.BAD_REQUEST);
    Assert.assertTrue(nameResponse.body.contains("Username must be 3-32"));

    ParsedRequest invalidPassword = new ParsedRequest();
    invalidPassword.setBody("{\"userName\":\"valid_name\",\"password\":\"short\"}");
    var passwordResponse = new handler.CreateUserHandler().handleRequest(invalidPassword).build();
    Assert.assertEquals(passwordResponse.status, StatusCodes.BAD_REQUEST);
    Assert.assertTrue(passwordResponse.body.contains("Password must be 8-128"));
    Mockito.verify(mockCollection, Mockito.never()).insertOne(Mockito.any());
  }

}
