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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.client.model.Sorts;
import com.ziyuan77.web.util.MongoJson;

/**
 * User feedback, stored in {@code chat.feedback}.
 */
@Service
public class FeedbackService {

    private static final Logger log = LoggerFactory.getLogger(FeedbackService.class);
    private static final String COLLECTION = "feedback";

    private final MongoTemplate mongo;
    private final ObjectMapper objectMapper;

    public FeedbackService(MongoTemplate mongo, ObjectMapper objectMapper) {
        this.mongo = mongo;
        this.objectMapper = objectMapper;
    }

    /** {@code POST /api/feedback}. */
    public Map<String, Object> submit(Map<String, Object> data) {
        Map<String, Object> payload = new LinkedHashMap<>();
        try {
            Document document = new Document(data == null ? Map.of() : data);
            document.remove("_id");
            document.put("created_at", new Date());
            mongo.getCollection(COLLECTION).insertOne(document);
            payload.put("success", true);
        } catch (Exception ex) {
            log.error("Error submitting feedback: {}", ex.getMessage());
            payload.put("success", false);
            payload.put("error", ex.getMessage());
        }
        return payload;
    }

    /** {@code GET /api/admin/feedback} - the list is double encoded like Flask did. */
    public Map<String, Object> list() {
        Map<String, Object> payload = new LinkedHashMap<>();
        try {
            List<Document> documents = mongo.getCollection(COLLECTION).find()
                    .sort(Sorts.descending("created_at"))
                    .into(new ArrayList<>());
            payload.put("success", true);
            payload.put("feedback", MongoJson.dumps(objectMapper, documents));
        } catch (Exception ex) {
            log.error("Error getting feedback: {}", ex.getMessage());
            payload.put("success", false);
            payload.put("error", ex.getMessage());
        }
        return payload;
    }
}
