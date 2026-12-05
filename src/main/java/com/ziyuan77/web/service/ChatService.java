package com.ziyuan77.web.service;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

import com.mongodb.client.model.Sorts;

import com.ziyuan77.web.util.DateTimes;
import com.ziyuan77.web.util.PasswordHasher;

/**
 * The chat feature of the site: the public message board, the friend system and
 * user accounts.  Everything lives in the {@code chat} database, in the
 * {@code messages} and {@code users} collections, exactly like the Python code.
 */
@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private final MongoTemplate mongo;

    public ChatService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    // ------------------------------------------------------------------
    // public message board
    // ------------------------------------------------------------------

    /**
     * {@code GET /get_messages} - ascending by timestamp, without the internal
     * {@code _id} (the Flask view projected it away as well).
     */
    public List<Document> messages() {
        List<Document> documents = mongo.getCollection("messages").find()
                .projection(new Document("_id", 0))
                .sort(Sorts.descending("timestamp"))
                .into(new ArrayList<>());
        java.util.Collections.reverse(documents);
        return documents;
    }

    /** {@code socket event: message}. */
    public Map<String, Object> saveMessage(Map<String, Object> data) {
        Document document = new Document(data);
        document.remove("_id");
        Object timestamp = document.get("timestamp");
        if (timestamp == null) {
            document.put("timestamp", DateTimes.dateTime());
        }
        document.putIfAbsent("type", "public");
        mongo.getCollection("messages").insertOne(document);
        Map<String, Object> result = new LinkedHashMap<>(data);
        result.put("_id", document.getObjectId("_id").toHexString());
        result.put("timestamp", document.get("timestamp"));
        return result;
    }

    /** {@code socket event: private_message}. */
    public Map<String, Object> savePrivateMessage(Map<String, Object> data) {
        Document document = new Document(data);
        document.remove("_id");
        document.put("timestamp", DateTimes.dateTime());
        document.put("message_type", "private");
        mongo.getCollection("messages").insertOne(document);
        Map<String, Object> result = new LinkedHashMap<>(data);
        result.put("_id", document.getObjectId("_id").toHexString());
        result.put("timestamp", document.get("timestamp"));
        result.put("message_type", "private");
        return result;
    }

    public void markUnread(String messageId) {
        var objectId = com.ziyuan77.web.util.MongoJson.toObjectId(messageId);
        if (objectId == null) {
            return;
        }
        mongo.getCollection("messages").updateOne(
                new Document("_id", objectId),
                new Document("$set", new Document("unread", true)));
    }

    /** {@code POST /clean}. */
    public void deleteAllMessages() {
        mongo.getCollection("messages").deleteMany(new Document());
    }

    // ------------------------------------------------------------------
    // users / friends
    // ------------------------------------------------------------------

    public Document findUser(String username) {
        return mongo.getCollection("users").find(new Document("username", username)).first();
    }

    public boolean userExists(String username) {
        return findUser(username) != null;
    }

    /** {@code POST /register}. */
    public boolean register(String username, String password) {
        if (userExists(username)) {
            return false;
        }
        Document user = new Document("username", username)
                .append("password", PasswordHasher.hash(password))
                .append("friends", new ArrayList<String>())
                .append("created_at", new Date());
        mongo.getCollection("users").insertOne(user);
        log.info("Registered new user {}", username);
        return true;
    }

    /** {@code POST /login}. */
    public boolean authenticate(String username, String password) {
        Document user = findUser(username);
        if (user == null) {
            return false;
        }
        String stored = user.getString("password");
        if (stored == null) {
            return false;
        }
        boolean valid = PasswordHasher.verify(password, stored);
        if (valid && !stored.startsWith("pbkdf2:sha256:" + 260_000)) {
            // transparently upgrade legacy / differently parameterised hashes
            mongo.getCollection("users").updateOne(new Document("_id", user.getObjectId("_id")),
                    new Document("$set", new Document("password", PasswordHasher.hash(password))));
        }
        return valid;
    }

    @SuppressWarnings("unchecked")
    public List<String> friends(String username) {
        Document user = findUser(username);
        if (user == null) {
            return List.of();
        }
        Object friends = user.get("friends");
        if (friends instanceof List<?> list) {
            List<String> result = new ArrayList<>(list.size());
            for (Object item : list) {
                result.add(String.valueOf(item));
            }
            return result;
        }
        return List.of();
    }

    public void addFriend(String username, String friend) {
        mongo.getCollection("users").updateOne(
                new Document("username", username),
                new Document("$push", new Document("friends", friend)));
        mongo.getCollection("users").updateOne(
                new Document("username", friend),
                new Document("$push", new Document("friends", username)));
    }

    public void removeFriend(String username, String friend) {
        mongo.getCollection("users").updateOne(
                new Document("username", username),
                new Document("$pull", new Document("friends", friend)));
    }

    public boolean areFriends(String username, String friend) {
        return friends(username).contains(friend);
    }

    /** All chat accounts as plain JSON maps (administrator user list). */
    public List<Map<String, Object>> userSummaries() {
        List<Map<String, Object>> summaries = new ArrayList<>();
        for (Document user : mongo.getCollection("users").find()
                .sort(Sorts.ascending("username"))
                .into(new ArrayList<>())) {
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("username", user.getString("username"));
            summary.put("friends", friends(user.getString("username")));
            Object createdAt = user.get("created_at");
            summary.put("created_at", createdAt instanceof Date date ? date.getTime() : null);
            summaries.add(summary);
        }
        return summaries;
    }

}
