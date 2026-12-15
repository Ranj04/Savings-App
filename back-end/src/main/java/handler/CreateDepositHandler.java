package handler;

import com.google.gson.JsonObject;
import org.bson.types.ObjectId;
import request.ParsedRequest;
import response.HttpResponseBuilder;
import response.RestApiAppResponse;
import service.MoneyService;

/**
 * "Set aside" usable money from an account into one of its goals.
 * Body: { accountId, goalId, amount }
 */
public class CreateDepositHandler implements BaseHandler {

    private final MoneyService money = new MoneyService();

    @Override
    public HttpResponseBuilder handleRequest(ParsedRequest request) {
        var auth = AuthFilter.doFilter(request);
        if (!auth.isLoggedIn) return new HttpResponseBuilder().setStatus(StatusCodes.UNAUTHORIZED);

        JsonObject json;
        try {
            json = GsonTool.GSON.fromJson(request.getBody(), JsonObject.class);
        } catch (RuntimeException e) {
            json = null;
        }
        if (json == null || !json.has("accountId") || !json.has("goalId") || !json.has("amount")) {
            return new HttpResponseBuilder().setStatus(StatusCodes.BAD_REQUEST)
                    .setBody(new RestApiAppResponse<>(false, null, "accountId, goalId, amount are required"));
        }

        String accountId;
        String goalId;
        double amount;
        try {
            accountId = IdUtil.asId(json.get("accountId"));
            goalId = IdUtil.asId(json.get("goalId"));
            amount = json.get("amount").getAsDouble();
        } catch (RuntimeException e) {
            return new HttpResponseBuilder().setStatus(StatusCodes.BAD_REQUEST)
                    .setBody(new RestApiAppResponse<>(false, null, "amount must be numeric"));
        }
        if (accountId == null || goalId == null) {
            return new HttpResponseBuilder().setStatus(StatusCodes.BAD_REQUEST)
                    .setBody(new RestApiAppResponse<>(false, null, "Invalid accountId or goalId"));
        }

        try {
            var tx = money.allocate(auth.userName, new ObjectId(accountId), new ObjectId(goalId), amount);
            return new HttpResponseBuilder().setStatus(StatusCodes.OK)
                    .setBody(new RestApiAppResponse<>(true, tx, null));
        } catch (MoneyService.MoneyException e) {
            return new HttpResponseBuilder().setStatus(StatusCodes.forCode(e.status))
                    .setBody(new RestApiAppResponse<>(false, null, e.getMessage()));
        } catch (IllegalArgumentException e) {
            return new HttpResponseBuilder().setStatus(StatusCodes.BAD_REQUEST)
                    .setBody(new RestApiAppResponse<>(false, null, "Invalid id format"));
        }
    }
}
