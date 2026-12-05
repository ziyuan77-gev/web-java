package com.ziyuan77.web.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.bson.Document;
import org.bson.types.ObjectId;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Conversion helpers between Mongo documents, the legacy "extended JSON" the
 * browser code expects ({"$oid": ...} / {"$date": ...}) and plain JSON.
 */
public final class MongoJson {

    private MongoJson() {
    }

    /** Converts a document to the Mongo extended JSON representation. */
    public static Map<String, Object> extended(Document document) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : document.entrySet()) {
            result.put(entry.getKey(), extendedValue(entry.getValue()));
        }
        return result;
    }

    public static List<Map<String, Object>> extendedList(List<Document> documents) {
        List<Map<String, Object>> result = new ArrayList<>(documents.size());
        for (Document document : documents) {
            result.add(extended(document));
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private static Object extendedValue(Object value) {
        if (value instanceof ObjectId objectId) {
            Map<String, Object> wrapper = new LinkedHashMap<>();
            wrapper.put("$oid", objectId.toHexString());
            return wrapper;
        }
        if (value instanceof java.util.Date date) {
            Map<String, Object> wrapper = new LinkedHashMap<>();
            wrapper.put("$date", date.getTime());
            return wrapper;
        }
        if (value instanceof Document nested) {
            return extended(nested);
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            map.forEach((key, nested) -> result.put(String.valueOf(key), extendedValue(nested)));
            return result;
        }
        if (value instanceof List<?> list) {
            List<Object> result = new ArrayList<>(list.size());
            for (Object item : list) {
                result.add(extendedValue(item));
            }
            return result;
        }
        return value;
    }

    /**
     * Renders a list of documents the way {@code bson.json_util.dumps()} did, i.e.
     * as a JSON <em>string</em> that the browser then parses again.
     */
    public static String dumps(ObjectMapper mapper, List<Document> documents) {
        try {
            return mapper.writeValueAsString(extendedList(documents));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to serialise documents", ex);
        }
    }

    public static ObjectId toObjectId(String value) {
        if (value == null || !ObjectId.isValid(value)) {
            return null;
        }
        return new ObjectId(value);
    }
}
