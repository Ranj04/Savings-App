package handler;

import dao.AuthDao;
import dao.UserDao;
import dto.AuthDto;
import dto.UserDto;
import org.bson.Document;
import request.ParsedRequest;
import response.HttpResponseBuilder;
import response.RestApiAppResponse;
import security.PasswordUtil;
import security.RateLimiter;
import security.TokenUtil;

import com.google.gson.annotations.SerializedName;

import java.time.Instant;

public class CreateUserHandler implements BaseHandler {

    private static class CreateUserRequest {
        @SerializedName(value = "userName", alternate = {"username"})
        String userName;
        String password;
    }

    @Override
    public HttpResponseBuilder handleRequest(ParsedRequest request) {
        if (!RateLimiter.allowRegistration(request.getClientIp())) {
            return new HttpResponseBuilder().setStatus("429 Too Many Requests")
                    .setBody(new RestApiAppResponse<>(false, "Too many attempts, try again later"));
        }

        CreateUserRequest body;
        try {
            body = GsonTool.GSON.fromJson(request.getBody(), CreateUserRequest.class);
        } catch (RuntimeException e) {
            body = null;
        }
        if (body == null || body.userName == null) {
            return new HttpResponseBuilder().setStatus("400 Bad Request")
                    .setBody(new RestApiAppResponse<>(false, "Missing username or password"));
        }
        String userName = body.userName.trim();
        if (userName.length() < 3 || userName.length() > 32
                || !userName.matches("[A-Za-z0-9._-]+")) {
            return new HttpResponseBuilder().setStatus("400 Bad Request")
                    .setBody(new RestApiAppResponse<>(false,
                            "Username must be 3-32 characters and use only letters, numbers, '.', '_' or '-'."));
        }
        UserDao userDao = UserDao.getInstance();
        var query = new Document("userName", userName);
        var resultQ = userDao.query(query);
        if (!resultQ.isEmpty()) {
            return new HttpResponseBuilder().setStatus("409 Conflict")
                    .setBody(new RestApiAppResponse<>(false, "Username already taken"));
        }
        if (body.password == null) {
            return new HttpResponseBuilder().setStatus("400 Bad Request")
                    .setBody(new RestApiAppResponse<>(false, "Missing username or password"));
        }
        if (body.password.length() < 8 || body.password.length() > 128) {
            return new HttpResponseBuilder().setStatus("400 Bad Request")
                    .setBody(new RestApiAppResponse<>(false, "Password must be 8-128 characters."));
        }
        UserDto userDto = new UserDto();
        userDto.setUserName(userName);
        userDto.setPassword(PasswordUtil.hash(body.password));
        userDto.setBalance(0.0);
        userDto.setDebt(0.0);
        userDto.setInterest(1.1);
        userDao.put(userDto);

        // Auto-login: create auth token
        AuthDao authDao = AuthDao.getInstance();
        AuthDto authDto = new AuthDto();
        authDto.setUserName(userDto.getUserName());
        long nowSec = Instant.now().getEpochSecond();
        long ttlSec = 86_400L; // 24h
        authDto.setExpireTime(nowSec + ttlSec);
        String token = TokenUtil.newToken(); // opaque, unguessable session id
        authDto.setHash(TokenUtil.hashToken(token));
        authDao.put(authDto);

        return new HttpResponseBuilder()
                .setStatus("201 Created")
                .setHeader("Set-Cookie", CookieUtil.authCookie(token))
                .setHeader("Content-Type", "application/json")
                .setBody(new RestApiAppResponse<>(true, "User created and logged in"));
    }
}
