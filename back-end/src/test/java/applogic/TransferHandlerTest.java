package applogic;

import dto.TransactionDto;
import dto.UserDto;
import handler.GsonTool;
import handler.StatusCodes;
import handler.TransferHandler;
import org.bson.Document;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.testng.Assert;
import org.testng.annotations.Test;
import request.ParsedRequest;

import java.util.ArrayList;
import java.util.List;
import com.mongodb.client.result.UpdateResult;
import org.bson.conversions.Bson;

public class TransferHandlerTest {

    @Test(singleThreaded = true)
    public void makeTransfer(){
        var tools = new CollectionTestTools();

        var auth = tools.createLogin();
        var handler = new TransferHandler();

        String recipient = "recipient-" + Math.random();
        double amount = 50.0;

        ParsedRequest parsedRequest = new ParsedRequest();
        parsedRequest.setPath("/transfer");
        parsedRequest.setCookieValue("auth", String.valueOf(Math.random()));
        TransactionDto transaction = new TransactionDto();
        transaction.setAmount(amount);
        transaction.setToId(recipient);
        parsedRequest.setBody(GsonTool.GSON.toJson(transaction));

        // The handler issues two user lookups: first the sender, then the recipient.
        // They must be distinct users, otherwise the "cannot transfer to yourself" guard trips.
        UserDto fromUser = new UserDto();
        fromUser.setUserName(auth.getUserName());
        fromUser.setBalance(200.0);

        UserDto toUser = new UserDto();
        toUser.setUserName(recipient);
        toUser.setBalance(0.0);

        Mockito.doReturn(new ArrayList<>(List.of(fromUser.toDocument())),
                        new ArrayList<>(List.of(toUser.toDocument())))
                .when(tools.userfindIterable).into(Mockito.any());
        Mockito.doReturn(UpdateResult.acknowledged(1, 1L, null))
                .when(tools.mockUserCollection).updateOne((Bson) Mockito.any(), (Bson) Mockito.any());

        ArgumentCaptor<Document> transactionCaptor = ArgumentCaptor.forClass(Document.class);

        var builder = handler.handleRequest(parsedRequest);
        var res = builder.build();
        Assert.assertEquals(res.status, StatusCodes.OK);
        Assert.assertFalse(res.body.contains("password"));
        Assert.assertFalse(res.body.contains("userName"));

        ArgumentCaptor<Bson> updateFilter = ArgumentCaptor.forClass(Bson.class);
        ArgumentCaptor<Bson> update = ArgumentCaptor.forClass(Bson.class);
        Mockito.verify(tools.mockUserCollection, Mockito.times(2))
                .updateOne(updateFilter.capture(), update.capture());
        Document debitFilter = (Document) updateFilter.getAllValues().get(0);
        Assert.assertEquals(debitFilter.getString("userName"), auth.getUserName());
        Assert.assertEquals(((Document) debitFilter.get("balance")).getDouble("$gte"), amount);
        Assert.assertEquals(((Document) ((Document) update.getAllValues().get(0)).get("$inc"))
                .getDouble("balance"), -amount);

        Mockito.verify(tools.mockTransactionCollection).insertOne(transactionCaptor.capture());
        var allTransactions = transactionCaptor.getAllValues();
        Assert.assertEquals(allTransactions.get(0).get("userId"), auth.getUserName());
        Assert.assertEquals(allTransactions.get(0).get("toId"), recipient);
        Assert.assertEquals(allTransactions.get(0).get("amount"), amount);
        Assert.assertEquals(allTransactions.get(0).get("transactionType"), "Transfer");
    }

    @Test(singleThreaded = true)
    public void insufficientFundsDoesNotCreditRecipient() {
        var tools = new CollectionTestTools();
        var auth = tools.createLogin();
        UserDto from = new UserDto();
        from.setUserName(auth.getUserName());
        from.setBalance(10.0);
        UserDto to = new UserDto();
        to.setUserName("recipient");
        to.setBalance(0.0);
        Mockito.doReturn(new ArrayList<>(List.of(from.toDocument())),
                        new ArrayList<>(List.of(to.toDocument())))
                .when(tools.userfindIterable).into(Mockito.any());
        Mockito.doReturn(UpdateResult.acknowledged(0, 0L, null))
                .when(tools.mockUserCollection).updateOne((Bson) Mockito.any(), (Bson) Mockito.any());

        ParsedRequest request = new ParsedRequest();
        request.setCookieValue("auth", "raw-token");
        request.setBody("{\"toId\":\"recipient\",\"amount\":50}");
        var response = new TransferHandler().handleRequest(request).build();

        Assert.assertEquals(response.status, StatusCodes.BAD_REQUEST);
        Assert.assertTrue(response.body.contains("Not enough funds"));
        Mockito.verify(tools.mockUserCollection, Mockito.times(1))
                .updateOne((Bson) Mockito.any(), (Bson) Mockito.any());
        Mockito.verify(tools.mockTransactionCollection, Mockito.never()).insertOne(Mockito.any());
    }

    @Test(singleThreaded = true)
    public void missingRecipientAtCreditRefundsSender() {
        var tools = new CollectionTestTools();
        var auth = tools.createLogin();
        UserDto from = new UserDto();
        from.setUserName(auth.getUserName());
        from.setBalance(100.0);
        UserDto to = new UserDto();
        to.setUserName("recipient");
        to.setBalance(0.0);
        Mockito.doReturn(new ArrayList<>(List.of(from.toDocument())),
                        new ArrayList<>(List.of(to.toDocument())))
                .when(tools.userfindIterable).into(Mockito.any());
        // Debit succeeds, credit to the recipient matches nothing, refund succeeds.
        Mockito.doReturn(UpdateResult.acknowledged(1, 1L, null),
                        UpdateResult.acknowledged(0, 0L, null),
                        UpdateResult.acknowledged(1, 1L, null))
                .when(tools.mockUserCollection).updateOne((Bson) Mockito.any(), (Bson) Mockito.any());

        ParsedRequest request = new ParsedRequest();
        request.setCookieValue("auth", "raw-token");
        request.setBody("{\"toId\":\"recipient\",\"amount\":50}");
        var response = new TransferHandler().handleRequest(request).build();

        Assert.assertEquals(response.status, StatusCodes.BAD_REQUEST);
        ArgumentCaptor<Bson> filters = ArgumentCaptor.forClass(Bson.class);
        ArgumentCaptor<Bson> updates = ArgumentCaptor.forClass(Bson.class);
        Mockito.verify(tools.mockUserCollection, Mockito.times(3))
                .updateOne(filters.capture(), updates.capture());
        Assert.assertEquals(((Document) filters.getAllValues().get(2)).getString("userName"), auth.getUserName());
        Assert.assertEquals(((Document) ((Document) updates.getAllValues().get(2)).get("$inc"))
                .getDouble("balance"), 50.0);
        Mockito.verify(tools.mockTransactionCollection, Mockito.never()).insertOne(Mockito.any());
    }
}
