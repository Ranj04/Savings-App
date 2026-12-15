package handler;

import dao.TransactionDao;
import dao.UserDao;
import dto.TransactionDto;
import dto.TransactionType;
import dto.TransferRequestDto;

import dto.UserDto;
import org.bson.Document;
import request.ParsedRequest;
import response.HttpResponseBuilder;
import response.RestApiAppResponse;

import java.util.List;
import java.util.Map;

public class TransferHandler implements BaseHandler {

    @Override
    public HttpResponseBuilder handleRequest(ParsedRequest request) {
        AuthFilter.AuthResult authResult = AuthFilter.doFilter(request);
        if (!authResult.isLoggedIn) {
            return new HttpResponseBuilder().setStatus(StatusCodes.UNAUTHORIZED);
        }

        UserDao userDao = UserDao.getInstance();

        TransferRequestDto transferRequestDto;
        try {
            transferRequestDto = GsonTool.GSON.fromJson(request.getBody(), TransferRequestDto.class);
        } catch (RuntimeException e) {
            transferRequestDto = null;
        }

        // A missing or non-positive amount must be rejected. Without this check a
        // negative amount would *increase* the sender's balance and drain the
        // recipient's — a fund-theft bug.
        if (transferRequestDto == null || transferRequestDto.toId == null
                || !Double.isFinite(transferRequestDto.amount)
                || transferRequestDto.amount <= 0 || transferRequestDto.amount > 1_000_000_000d) {
            return new HttpResponseBuilder().setStatus("400 Bad Request")
                    .setBody(new RestApiAppResponse<>(false,
                            "An amount between 0 and 1,000,000,000 and a recipient are required."));
        }

        List<UserDto> fromList = userDao.query(new Document("userName", authResult.userName));
        if (fromList.isEmpty()) {
            return new HttpResponseBuilder().setStatus("400 Bad Request")
                    .setBody(new RestApiAppResponse<>(false, "Invalid from user."));
        }
        UserDto fromUser = fromList.get(0);

        List<UserDto> toList = userDao.query(new Document("userName", transferRequestDto.toId));
        if (toList.isEmpty()) {
            return new HttpResponseBuilder().setStatus("400 Bad Request")
                    .setBody(new RestApiAppResponse<>(false, "Invalid user to transfer."));
        }
        UserDto toUser = toList.get(0);

        if (fromUser.getUserName().equals(toUser.getUserName())) {
            return new HttpResponseBuilder().setStatus("400 Bad Request")
                    .setBody(new RestApiAppResponse<>(false, "Cannot transfer to yourself."));
        }

        if (!userDao.tryDebitBalance(fromUser.getUserName(), transferRequestDto.amount)) {
            return new HttpResponseBuilder().setStatus("400 Bad Request")
                    .setBody(new RestApiAppResponse<>(false, "Not enough funds."));
        }
        if (!userDao.creditBalance(toUser.getUserName(), transferRequestDto.amount)) {
            // Recipient vanished between lookup and credit: give the sender their money back.
            userDao.creditBalance(fromUser.getUserName(), transferRequestDto.amount);
            return new HttpResponseBuilder().setStatus("400 Bad Request")
                    .setBody(new RestApiAppResponse<>(false, "Invalid user to transfer."));
        }

        TransactionDao transactionDao = TransactionDao.getInstance();
        var transaction = new TransactionDto();
        transaction.setTransactionType(TransactionType.Transfer);
        transaction.setAmount(transferRequestDto.amount);
        transaction.setToId(transferRequestDto.toId);
        transaction.setUserId(authResult.userName);
        transactionDao.put(transaction);

        // Never return either user document: it contains private account metadata.
        var res = new RestApiAppResponse<>(true, Map.of("amount", transferRequestDto.amount), null);
        return new HttpResponseBuilder().setStatus("200 OK").setBody(res);
    }

}
