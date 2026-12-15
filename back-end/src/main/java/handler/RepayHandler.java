package handler;

import dao.TransactionDao;
import dao.UserDao;
import dto.TransactionDto;
import dto.TransactionType;
import org.bson.Document;
import request.ParsedRequest;
import response.HttpResponseBuilder;
import response.RestApiAppResponse;

public class RepayHandler implements BaseHandler{

    public HttpResponseBuilder handleRequest(ParsedRequest request) {

        AuthFilter.AuthResult authResult = AuthFilter.doFilter(request);
        if (!authResult.isLoggedIn) {
            return new HttpResponseBuilder().setStatus(StatusCodes.UNAUTHORIZED);
        }

        var transactionDto = new TransactionDto();
        transactionDto.setTransactionType(TransactionType.Repay);
        TransactionDao transactionDao = TransactionDao.getInstance();
        HttpResponseBuilder res = new HttpResponseBuilder();

        UserDao userDao = UserDao.getInstance();
        var userRes = userDao.query(new Document("userName", authResult.userName));
        if (userRes.isEmpty()) {
            return res.setStatus(StatusCodes.NOT_FOUND)
                    .setBody(new RestApiAppResponse<>(false, null, "User not found"));
        }

        transactionDto.setUserId(userRes.get(0).getUserName());

        if(userRes.get(0).getDebt() >= 1000){
            userRes.get(0).setInterest(1.2);
        }

        if(userRes.get(0).getBalance() < (userRes.get(0).getDebt() * userRes.get(0).getInterest())){
            transactionDto.setAmount(0.0);
            userDao.put(userRes.get(0));
            transactionDao.put(transactionDto);
            return res.setStatus(StatusCodes.BAD_REQUEST)
                    .setBody(new RestApiAppResponse<>(false, null,
                            "Repayment denied, you don't have enough balance"));
        }

        transactionDto.setAmount(userRes.get(0).getDebt() * userRes.get(0).getInterest());

        userRes.get(0).setBalance(userRes.get(0).getBalance() -
                (userRes.get(0).getDebt() * userRes.get(0).getInterest()));
        userRes.get(0).setDebt(0.0);
        userRes.get(0).setInterest(1.1);

        userDao.put(userRes.get(0));
        transactionDao.put(transactionDto);
        return res.setStatus(StatusCodes.OK)
                .setBody(new RestApiAppResponse<>(true, null, "Repayment completed"));
    }
}
