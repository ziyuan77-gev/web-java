package com.ziyuan77.web.ws;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One frame of the browser/server protocol:
 * {@code {"e":"event","d":{...},"a":7}}.
 */
public class SocketMessage {

    private String e;
    private Object d;
    private Long a;

    public SocketMessage() {
    }

    public SocketMessage(String event, Object data) {
        this.e = event;
        this.d = data;
    }

    public String getE() {
        return e;
    }

    public void setE(String e) {
        this.e = e;
    }

    public Object getD() {
        return d;
    }

    public void setD(Object d) {
        this.d = d;
    }

    public Long getA() {
        return a;
    }

    public void setA(Long a) {
        this.a = a;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> dataAsMap() {
        if (d instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return new LinkedHashMap<>();
    }

    public String string(String key) {
        Object value = dataAsMap().get(key);
        return value == null ? null : String.valueOf(value);
    }

    public Integer integer(String key) {
        Object value = dataAsMap().get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public java.util.List<String> stringList(String key) {
        Object value = dataAsMap().get(key);
        if (value instanceof java.util.List<?> list) {
            java.util.List<String> result = new java.util.ArrayList<>(list.size());
            for (Object item : list) {
                result.add(item == null ? null : String.valueOf(item));
            }
            return result;
        }
        return java.util.List.of();
    }
}
