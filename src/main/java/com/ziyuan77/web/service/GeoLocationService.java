package com.ziyuan77.web.service;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ziyuan77.web.config.AppProperties;
import com.ziyuan77.web.util.DateTimes;

/**
 * Visitor IP / geolocation helpers (counterpart of the tail of
 * {@code app/mappings.py}).  Location lookups use the ip-api.com service; the
 * Chinese translations of countries, provinces and cities come from
 * {@code geo/location-maps.json}.
 */
@Service
public class GeoLocationService {

    private static final Logger log = LoggerFactory.getLogger(GeoLocationService.class);

    private final ObjectMapper objectMapper;
    private final AppProperties properties;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    private volatile Map<String, Object> maps;

    public GeoLocationService(ObjectMapper objectMapper, AppProperties properties) {
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public String currentTime() {
        return DateTimes.dateTime();
    }

    /** {@code X-Forwarded-For} aware client IP, like {@code get_visitor_ip()}. */
    public String visitorIp(String forwardedFor, String remoteAddr) {
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return remoteAddr == null ? "127.0.0.1" : remoteAddr;
    }

    public String location(String ip) {
        if (ip == null || ip.isBlank()) {
            return "未知";
        }
        if ("127.0.0.1".equals(ip) || "::1".equals(ip) || "localhost".equals(ip)
                || ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.16.")
                || ip.startsWith("172.17.") || ip.startsWith("172.18.") || ip.startsWith("172.19.")) {
            return "本地网络";
        }
        if (!properties.isGeoLookupEnabled()) {
            return "未知";
        }
        try {
            HttpRequest request = HttpRequest.newBuilder(
                            URI.create("http://ip-api.com/json/" + ip + "?lang=en"))
                    .timeout(Duration.ofSeconds(4))
                    .GET()
                    .build();
            HttpResponse<InputStream> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() != 200) {
                return "未知";
            }
            Map<?, ?> data;
            try (InputStream body = response.body()) {
                data = objectMapper.readValue(body, Map.class);
            }
            if (!"success".equals(data.get("status"))) {
                return "未知";
            }
            String country = translate("countries", String.valueOf(data.get("country")));
            String region = string(data.get("regionName"));
            String city = string(data.get("city"));
            if ("中国".equals(country)) {
                String province = translate("provinces", region);
                String translatedCity = translateCity(region, city);
                return country + " " + province + " " + translatedCity;
            }
            return country + " " + translate("provinces", region) + " " + city;
        } catch (Exception ex) {
            log.debug("Geolocation lookup for {} failed: {}", ip, ex.getMessage());
            return "未知";
        }
    }

    private static String string(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String translate(String section, String key) {
        Object sectionValue = maps().get(section);
        if (sectionValue instanceof Map<?, ?> map) {
            Object value = map.get(key);
            if (value != null) {
                return String.valueOf(value);
            }
        }
        return key;
    }

    private String translateCity(String region, String city) {
        Object cities = maps().get("cities");
        if (cities instanceof Map<?, ?> cityMap) {
            Object group = cityMap.get(region);
            if (group instanceof Map<?, ?> translations) {
                Object value = translations.get(city);
                if (value != null) {
                    return String.valueOf(value);
                }
            }
        }
        return city;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> maps() {
        Map<String, Object> local = maps;
        if (local == null) {
            try (InputStream input = getClass().getResourceAsStream("/geo/location-maps.json")) {
                local = objectMapper.readValue(input, Map.class);
                maps = local;
            } catch (Exception ex) {
                log.error("Unable to load geo/location-maps.json: {}", ex.getMessage());
                local = Map.of();
                maps = local;
            }
        }
        return local;
    }
}
