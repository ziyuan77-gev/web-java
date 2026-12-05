package com.ziyuan77.web.service;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.mongodb.client.model.Sorts;
import com.ziyuan77.web.util.MongoJson;

/**
 * CRUD for the "daily" (日常) entries stored in {@code chat.daily}.
 */
@Service
public class DailyService {

    private static final Logger log = LoggerFactory.getLogger(DailyService.class);
    private static final String COLLECTION = "daily";

    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;
    private final org.springframework.data.mongodb.core.MongoTemplate mongo;

    public DailyService(com.fasterxml.jackson.databind.ObjectMapper objectMapper,
                        org.springframework.data.mongodb.core.MongoTemplate mongo) {
        this.objectMapper = objectMapper;
        this.mongo = mongo;
    }

    /** {@code GET /api/admin/daily/entries} - the payload is double encoded. */
    public Map<String, Object> entries() {
        try {
            List<Document> documents = mongo.getCollection(COLLECTION).find()
                    .sort(Sorts.descending("date"))
                    .into(new ArrayList<>());
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("success", true);
            payload.put("entries", MongoJson.dumps(objectMapper, documents));
            return payload;
        } catch (Exception ex) {
            log.error("Error fetching daily entries: {}", ex.getMessage());
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("success", false);
            payload.put("error", "获取数据失败: " + ex.getMessage());
            return payload;
        }
    }

    public Map<String, Object> create(Map<String, Object> data) {
        if (data == null || data.get("date") == null || data.get("content") == null) {
            return failure("缺少必要的字段");
        }
        try {
            Document entry = new Document("date", String.valueOf(data.get("date")))
                    .append("content", String.valueOf(data.get("content")))
                    .append("rawContent", data.getOrDefault("rawContent", ""))
                    .append("images", data.getOrDefault("images", new ArrayList<>()))
                    .append("created_at", new Date());
            mongo.getCollection(COLLECTION).insertOne(entry);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("success", true);
            payload.put("id", entry.getObjectId("_id").toHexString());
            return payload;
        } catch (Exception ex) {
            log.error("Error creating daily entry: {}", ex.getMessage());
            return failure("创建记录失败: " + ex.getMessage());
        }
    }

    public Map<String, Object> update(Map<String, Object> data) {
        if (data == null || data.get("id") == null) {
            return failure("缺少ID字段");
        }
        ObjectId id = MongoJson.toObjectId(String.valueOf(data.get("id")));
        if (id == null) {
            return failure("记录未找到或未修改");
        }
        try {
            Document updates = new Document()
                    .append("date", data.get("date"))
                    .append("content", data.get("content"))
                    .append("rawContent", data.getOrDefault("rawContent", ""))
                    .append("images", data.getOrDefault("images", new ArrayList<>()))
                    .append("updated_at", new Date());
            var result = mongo.getCollection(COLLECTION).updateOne(
                    new Document("_id", id), new Document("$set", updates));
            if (result.getModifiedCount() > 0) {
                return success();
            }
            return failure("记录未找到或未修改");
        } catch (Exception ex) {
            log.error("Error updating daily entry: {}", ex.getMessage());
            return failure("更新记录失败");
        }
    }

    public Map<String, Object> delete(String id) {
        if (id == null || id.isBlank()) {
            return failure("缺少ID参数");
        }
        ObjectId objectId = MongoJson.toObjectId(id);
        if (objectId == null) {
            return failure("记录未找到");
        }
        try {
            var result = mongo.getCollection(COLLECTION).deleteOne(new Document("_id", objectId));
            if (result.getDeletedCount() > 0) {
                return success();
            }
            return failure("记录未找到");
        } catch (Exception ex) {
            log.error("Error deleting daily entry: {}", ex.getMessage());
            return failure("删除记录失败");
        }
    }

    private Map<String, Object> success() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", true);
        return payload;
    }

    private Map<String, Object> failure(String message) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", false);
        payload.put("error", message);
        return payload;
    }
}
