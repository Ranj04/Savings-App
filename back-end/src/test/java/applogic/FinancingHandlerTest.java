package applogic;

import dto.UserDto;
import handler.FinancingHandler;
import handler.StatusCodes;
import org.bson.Document;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.testng.Assert;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import request.ParsedRequest;

import java.util.ArrayList;
import java.util.List;

public class FinancingHandlerTest {

    @DataProvider(name = "financingCases")
    public Object[][] financingCases() {
        return new Object[][]{
                // startingBalance, startingDebt, requestAmount, status, expectedBalance, expectedDebt, recorded
                {700.0,  0.0,    1000.0, StatusCodes.OK,          1700.0, 1000.0, true},
                {400.0,  0.0,    1000.0, StatusCodes.BAD_REQUEST,  400.0,    0.0, false},
                {5000.0, 9000.0, 1000.0, StatusCodes.BAD_REQUEST, 5000.0, 9000.0, false},
        };
    }

    @Test(singleThreaded = true, dataProvider = "financingCases")
    public void financingTest(double startingBalance, double startingDebt, double requestAmount,
                              String expectedStatus, double expectedBalance, double expectedDebt,
                              boolean recorded) {

        var tools = new CollectionTestTools();
        var auth = tools.createLogin();
        var handler = new FinancingHandler();

        ParsedRequest parsedRequest = new ParsedRequest();
        parsedRequest.setPath("/financing");
        parsedRequest.setCookieValue("auth", String.valueOf(Math.random()));

        parsedRequest.setBody("{\"amount\":" + requestAmount
                + ",\"userId\":\"attacker\",\"transactionType\":\"Repay\"}");

        List<Document> userReturnList = new ArrayList<>();
        UserDto userDto = new UserDto();
        userDto.setBalance(startingBalance);
        userDto.setDebt(startingDebt);
        userDto.setUserName(auth.getUserName());
        userReturnList.add(userDto.toDocument());
        Mockito.doReturn(userReturnList).when(tools.userfindIterable).into(Mockito.any());

        var builder = handler.handleRequest(parsedRequest);
        var res = builder.build();
        Assert.assertEquals(res.status, expectedStatus);
        Assert.assertFalse(res.status.contains(userDto.getUserName()));

        ArgumentCaptor<Document> transactionCaptor = ArgumentCaptor.forClass(Document.class);

        if (recorded) {
            Mockito.verify(tools.mockTransactionCollection).insertOne(transactionCaptor.capture());
            var allTransactions = transactionCaptor.getAllValues();
            Assert.assertEquals(allTransactions.get(0).get("userId"), userDto.getUserName());
            Assert.assertEquals(allTransactions.get(0).get("amount"), requestAmount);
            Assert.assertEquals(allTransactions.get(0).get("transactionType"), "Financing");
        } else {
            Mockito.verify(tools.mockTransactionCollection, Mockito.never()).insertOne(Mockito.any());
        }

        ArgumentCaptor<Document> userCaptor = ArgumentCaptor.forClass(Document.class);

        if (recorded) {
            Mockito.verify(tools.mockUserCollection).insertOne(userCaptor.capture());
            var allUsers = userCaptor.getAllValues();
            Assert.assertEquals(allUsers.get(0).get("userName"), userDto.getUserName());
            Assert.assertEquals(allUsers.get(0).get("balance"), expectedBalance);
            Assert.assertEquals(allUsers.get(0).get("debt"), expectedDebt);
        } else {
            Mockito.verify(tools.mockUserCollection, Mockito.never()).insertOne(Mockito.any());
        }
    }

    @Test(singleThreaded = true, dataProvider = "invalidAmounts")
    public void rejectsInvalidAmount(String body) {
        var tools = new CollectionTestTools();
        tools.createLogin();
        ParsedRequest request = new ParsedRequest();
        request.setCookieValue("auth", "token");
        request.setBody(body);
        Assert.assertEquals(new FinancingHandler().handleRequest(request).build().status,
                StatusCodes.BAD_REQUEST);
        Mockito.verify(tools.mockTransactionCollection, Mockito.never()).insertOne(Mockito.any());
    }

    @DataProvider(name = "invalidAmounts")
    public Object[][] invalidAmounts() {
        return new Object[][]{{null}, {"{}"}, {"{\"amount\":\"nope\"}"},
                {"{\"amount\":\"NaN\"}"}, {"{\"amount\":0}"}, {"{\"amount\":1000000001}"}};
    }
}
