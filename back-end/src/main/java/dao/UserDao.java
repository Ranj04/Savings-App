package dao;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.result.UpdateResult;
import dto.UserDto;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.bson.Document;

public class UserDao extends BaseDao<UserDto> {

    private static UserDao instance;

    private UserDao(MongoCollection<Document> collection) {
        super(collection);
    }

    public static UserDao getInstance() {
        if (instance != null) {
            return instance;
        }
        instance = new UserDao(MongoConnection.getCollection("UserDao"));
        return instance;
    }

    public static UserDao getInstance(MongoCollection<Document> collection) {
        instance = new UserDao(collection);
        return instance;
    }

    public List<UserDto> query(Document filter) {
        return collection.find(filter)
                .into(new ArrayList<>())
                .stream()
                .map(UserDto::fromDocument)
                .collect(Collectors.toList());
    }

    /** Atomically debit a user only when the current balance covers the amount. */
    public boolean tryDebitBalance(String userName, double amount) {
        Document filter = new Document("userName", userName)
                .append("balance", new Document("$gte", amount));
        UpdateResult result = collection.updateOne(filter,
                new Document("$inc", new Document("balance", -amount)));
        return result.getMatchedCount() > 0;
    }

    /** Credit a user; returns false when no such user exists any more. */
    public boolean creditBalance(String userName, double amount) {
        UpdateResult result = collection.updateOne(new Document("userName", userName),
                new Document("$inc", new Document("balance", amount)));
        return result.getMatchedCount() > 0;
    }

}
