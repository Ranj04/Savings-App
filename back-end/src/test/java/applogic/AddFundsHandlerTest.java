package applogic;

import com.mongodb.client.result.UpdateResult;
import dto.AccountDto;
import handler.StatusCodes;
import handler.accounts.AddFundsHandler;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.mockito.Mockito;
import org.testng.Assert;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import request.ParsedRequest;

public class AddFundsHandlerTest {

    @DataProvider(name = "invalidAmounts")
    public Object[][] invalidAmounts() {
        return new Object[][]{{"\"NaN\""}, {"\"Infinity\""}, {"-1"}, {"0"}, {"\"not-a-number\""}};
    }

    @Test(singleThreaded = true, dataProvider = "invalidAmounts")
    public void rejectsInvalidAmounts(String amountJson) {
        var tools = new CollectionTestTools();
        tools.createLogin();
        ParsedRequest request = request(new ObjectId(), amountJson);

        Assert.assertEquals(new AddFundsHandler().handleRequest(request).build().status,
                StatusCodes.BAD_REQUEST);
        Mockito.verify(tools.mockAccountCollection, Mockito.never())
                .updateOne((Bson) Mockito.any(), (Bson) Mockito.any());
    }

    @Test(singleThreaded = true)
    public void acceptsValidAmount() {
        var tools = new CollectionTestTools();
        var auth = tools.createLogin();
        ObjectId id = new ObjectId();
        AccountDto account = new AccountDto();
        account.userName = auth.getUserName();
        account.name = "Cash";
        account.type = "savings";
        account.source = "manual";
        account.balance = 10.0;
        Document before = account.toDocument().append("_id", id);
        account.balance = 35.0;
        Document after = account.toDocument().append("_id", id);
        Mockito.doReturn(before, after).when(tools.accountfindIterable).first();
        Mockito.doReturn(UpdateResult.acknowledged(1, 1L, null))
                .when(tools.mockAccountCollection).updateOne((Bson) Mockito.any(), (Bson) Mockito.any());

        Assert.assertEquals(new AddFundsHandler().handleRequest(request(id, "25")).build().status,
                StatusCodes.OK);
        Mockito.verify(tools.mockAccountCollection)
                .updateOne((Bson) Mockito.any(), (Bson) Mockito.any());
    }

    private ParsedRequest request(ObjectId accountId, String amountJson) {
        ParsedRequest request = new ParsedRequest();
        request.setCookieValue("auth", "raw-token");
        request.setBody("{\"accountId\":\"" + accountId.toHexString() + "\",\"amount\":" + amountJson + "}");
        return request;
    }
}
