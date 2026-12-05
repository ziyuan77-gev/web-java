package com.ziyuan77.web.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Service;

import com.ziyuan77.web.config.AppProperties;

/**
 * Daily per-IP quota for the network diagnostics tools.  The browser shows the
 * remaining count from {@code /api/test_limit}; administrators are unlimited.
 */
@Service
public class NetworkQuotaService {

    private final AppProperties properties;
    private final Map<String, AtomicInteger> usage = new ConcurrentHashMap<>();
    private volatile LocalDate day = LocalDate.now(java.time.ZoneId.of("Asia/Shanghai"));

    public NetworkQuotaService(AppProperties properties) {
        this.properties = properties;
    }

    private void rollOverIfNeeded() {
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Shanghai"));
        if (!today.equals(day)) {
            day = today;
            usage.clear();
        }
    }

    public Map<String, Object> status(String ip, boolean admin) {
        rollOverIfNeeded();
        int limit = properties.getNetworkTestLimit();
        int used = usage.computeIfAbsent(ip, key -> new AtomicInteger()).get();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("ip", ip);
        payload.put("is_admin", admin);
        payload.put("limit", limit);
        payload.put("used", used);
        payload.put("remaining", admin ? limit : Math.max(0, limit - used));
        LocalDateTime reset = day.plusDays(1).atStartOfDay();
        payload.put("reset_time", reset.atZone(java.time.ZoneId.of("Asia/Shanghai"))
                .toOffsetDateTime().toString());
        return payload;
    }

    /** Records one tool invocation, returns false when the quota is exhausted. */
    public boolean consume(String ip, boolean admin) {
        rollOverIfNeeded();
        if (admin) {
            return true;
        }
        int limit = properties.getNetworkTestLimit();
        AtomicInteger counter = usage.computeIfAbsent(ip, key -> new AtomicInteger());
        return counter.incrementAndGet() <= limit;
    }
}
