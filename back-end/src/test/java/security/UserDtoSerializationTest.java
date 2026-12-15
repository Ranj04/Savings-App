package security;

import dto.UserDto;
import handler.GsonTool;
import org.testng.Assert;
import org.testng.annotations.Test;

public class UserDtoSerializationTest {

    @Test
    public void gsonNeverSerializesPasswordHash() {
        UserDto user = new UserDto();
        user.setUserName("alice");
        user.setPassword("secret-hash");
        String json = GsonTool.GSON.toJson(user);
        Assert.assertFalse(json.contains("secret-hash"));
        Assert.assertFalse(json.contains("password"));
    }
}
