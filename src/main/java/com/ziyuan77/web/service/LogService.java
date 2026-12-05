package com.ziyuan77.web.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.ziyuan77.web.config.AppProperties;

/**
 * Reads {@code logs/*.log} for the {@code /admin/logs} page.
 *
 * <p>Two line formats are understood: the pattern configured in
 * {@code application.yml} ({@code ts | LEVEL | logger | message}) and the legacy
 * Flask format ({@code [ts] [pid] [name] [LEVEL] message}).</p>
 */
@Service
public class LogService {

    private static final Logger log = LoggerFactory.getLogger(LogService.class);
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Pattern LEGACY = Pattern.compile(
            "^\\[(\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2})\\]\\s*\\[\\d+\\]\\s*\\[([^\\]]+)\\]\\s*\\[([A-Z]+)\\]\\s*(.*)$");

    private final AppProperties properties;

    public LogService(AppProperties properties) {
        this.properties = properties;
    }

    public Map<String, Object> query(String level, String search, String startDate, String endDate,
                                     int page, int pageSize) {
        List<Map<String, Object>> entries = readEntries();
        LocalDateTime start = parseDate(startDate, false);
        LocalDateTime end = parseDate(endDate, true);
        String searchTerm = search == null ? "" : search.toLowerCase();

        List<Map<String, Object>> filtered = new ArrayList<>();
        for (Map<String, Object> entry : entries) {
            String entryLevel = String.valueOf(entry.get("level"));
            if (level != null && !"all".equalsIgnoreCase(level)
                    && !entryLevel.equalsIgnoreCase(level)) {
                continue;
            }
            String message = String.valueOf(entry.get("message"));
            if (!searchTerm.isBlank() && !message.toLowerCase().contains(searchTerm)) {
                continue;
            }
            LocalDateTime timestamp = (LocalDateTime) entry.get("__timestamp");
            if (start != null && timestamp.isBefore(start)) {
                continue;
            }
            if (end != null && timestamp.isAfter(end)) {
                continue;
            }
            Map<String, Object> visible = new LinkedHashMap<>(entry);
            visible.remove("__timestamp");
            filtered.add(visible);
        }
        filtered.sort(Comparator.comparing(
                entry -> String.valueOf(entry.get("timestamp")), Comparator.reverseOrder()));

        int total = filtered.size();
        int safePageSize = pageSize <= 0 ? 50 : Math.min(pageSize, 500);
        int safePage = Math.max(page, 1);
        int from = Math.min((safePage - 1) * safePageSize, total);
        int to = Math.min(from + safePageSize, total);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("logs", new ArrayList<>(filtered.subList(from, to)));
        payload.put("total", total);
        return payload;
    }

    private List<Map<String, Object>> readEntries() {
        List<Map<String, Object>> entries = new ArrayList<>();
        Path directory = Paths.get(properties.getLogDirectory());
        if (!Files.isDirectory(directory)) {
            return entries;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory, "*.log*")) {
            for (Path file : stream) {
                if (!Files.isRegularFile(file)) {
                    continue;
                }
                try {
                    for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                        Map<String, Object> entry = parse(line);
                        if (entry != null) {
                            entries.add(entry);
                        }
                    }
                } catch (IOException ex) {
                    log.debug("Unable to read log file {}: {}", file, ex.getMessage());
                }
            }
        } catch (IOException ex) {
            log.debug("Unable to list log directory: {}", ex.getMessage());
            return entries;
        }
        entries.sort(Comparator.comparing(
                entry -> (LocalDateTime) entry.get("__timestamp"), Comparator.reverseOrder()));
        return entries;
    }

    private Map<String, Object> parse(String line) {
        String trimmed = line == null ? "" : line.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        String timestamp;
        String level;
        String module;
        String message;
        String[] parts = trimmed.split("\\s+\\|\\s+", 4);
        if (parts.length >= 4) {
            timestamp = parts[0];
            level = parts[1].trim();
            module = parts[2].trim();
            message = parts[3];
        } else {
            Matcher matcher = LEGACY.matcher(trimmed);
            if (!matcher.matches()) {
                return null;
            }
            timestamp = matcher.group(1);
            module = matcher.group(2);
            level = matcher.group(3);
            message = matcher.group(4);
        }
        LocalDateTime parsed;
        try {
            parsed = LocalDateTime.parse(timestamp, TIMESTAMP);
        } catch (Exception ex) {
            return null;
        }
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("timestamp", timestamp);
        entry.put("level", level);
        entry.put("module", module);
        entry.put("message", message);
        entry.put("__timestamp", parsed);
        return entry;
    }

    private LocalDateTime parseDate(String value, boolean endOfDay) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            LocalDate date = LocalDate.parse(value.trim());
            return endOfDay ? date.atTime(23, 59, 59) : date.atStartOfDay();
        } catch (Exception ex) {
            return null;
        }
    }
}
