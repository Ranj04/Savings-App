package handler;

import dao.TransactionDao;
import dao.UserDao;
import dto.TransactionDto;
import dto.TransactionType;
import org.bson.Document;
import request.ParsedRequest;
import response.HttpResponseBuilder;
import response.RestApiAppResponse;

public class FinancingHandler implements BaseHandler{

    private static class FinancingRequest {
        Double amount;
    }

    public HttpResponseBuilder handleRequest(ParsedRequest request) {

        //can not make a loan if a user already has debt
        //upper limit of amount of debt is twice of balance
        //

        AuthFilter.AuthResult authResult = AuthFilter.doFilter(request);
        if (!authResult.isLoggedIn) {
            return new HttpResponseBuilder().setStatus(StatusCodes.UNAUTHORIZED);
        }

        FinancingRequest body;
        try {
            body = GsonTool.GSON.fromJson(request.getBody(), FinancingRequest.class);
        } catch (RuntimeException e) {
            body = null;
        }
        if (body == null || body.amount == null || !Double.isFinite(body.amount)
                || body.amount <= 0 || body.amount > 1_000_000_000d) {
            return new HttpResponseBuilder().setStatus(StatusCodes.BAD_REQUEST)
                    .setBody(new RestApiAppResponse<>(false, null,
                            "Amount must be between 0 and 1,000,000,000"));
        }

        TransactionDto transactionDto = new TransactionDto();
        transactionDto.setAmount(body.amount);
        transactionDto.setTransactionType(TransactionType.Financing);
        TransactionDao transactionDao = TransactionDao.getInstance();
        HttpResponseBuilder res = new HttpResponseBuilder();

        UserDao userDao = UserDao.getInstance();
        var userRes = userDao.query(new Document("userName", authResult.userName));
        if (userRes.isEmpty()) {
            return res.setStatus(StatusCodes.NOT_FOUND)
                    .setBody(new RestApiAppResponse<>(false, null, "User not found"));
        }

        transactionDto.setUserId(userRes.get(0).getUserName());

        if(userRes.get(0).getBalance() * 2 < transactionDto.getAmount()){
            return res.setStatus(StatusCodes.BAD_REQUEST)
                    .setBody(new RestApiAppResponse<>(false, null,
                            "Financing denied, not enough balance"));
        }

        if(userRes.get(0).getDebt() > 0.0){
            return res.setStatus(StatusCodes.BAD_REQUEST)
                    .setBody(new RestApiAppResponse<>(false, null,
                            "Financing denied, you already have debt"));
        }

        userRes.get(0).setBalance(userRes.get(0).getBalance() + transactionDto.getAmount());
        userRes.get(0).setDebt(transactionDto.getAmount());

        userDao.put(userRes.get(0));
        transactionDao.put(transactionDto);
        return res.setStatus(StatusCodes.OK)
                .setBody(new RestApiAppResponse<>(true, null, "Financing approved"));
    }
}
