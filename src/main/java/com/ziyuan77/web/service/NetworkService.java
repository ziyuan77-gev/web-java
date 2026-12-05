package com.ziyuan77.web.service;

import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.xbill.DNS.Lookup;
import org.xbill.DNS.Record;
import org.xbill.DNS.Type;

/**
 * Network diagnostics used by the {@code /ping}, {@code /api/*} and
 * {@code /scan_ports} endpoints (the counterpart of {@code app/network.py}).
 */
@Service
public class NetworkService {

    private static final Logger log = LoggerFactory.getLogger(NetworkService.class);

    public static final int TIMEOUT_SECONDS = 1;
    public static final int MAX_THREADS = 100;

    public static final Map<Integer, String> COMMON_PORTS = Map.ofEntries(
            Map.entry(21, "FTP"),
            Map.entry(22, "SSH"),
            Map.entry(23, "Telnet"),
            Map.entry(25, "SMTP"),
            Map.entry(53, "DNS"),
            Map.entry(80, "HTTP"),
            Map.entry(110, "POP3"),
            Map.entry(143, "IMAP"),
            Map.entry(443, "HTTPS"),
            Map.entry(445, "SMB"),
            Map.entry(3306, "MySQL"),
            Map.entry(3389, "RDP"),
            Map.entry(5432, "PostgreSQL"),
            Map.entry(6379, "Redis"),
            Map.entry(8080, "HTTP Proxy"));

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    // ------------------------------------------------------------------
    // ping / tcp ping
    // ------------------------------------------------------------------

    /** {@code GET /api/ping}. */
    public Map<String, Object> ping(String target) {
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        List<String> command = windows
                ? List.of("ping", "-n", "1", "-w", "3000", target)
                : List.of("ping", "-c", "1", "-W", "3", target);
        try {
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.redirectErrorStream(true);
            Process process = builder.start();
            java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
            try (InputStream input = process.getInputStream()) {
                input.transferTo(buffer);
            }
            process.waitFor(6, TimeUnit.SECONDS);
            // the console encoding differs per platform/locale, but the tokens we
            // look for ("ttl=", "ms") are pure ASCII and survive ISO-8859-1 decoding
            String output = buffer.toString(java.nio.charset.StandardCharsets.ISO_8859_1);
            boolean replied = output.toLowerCase(Locale.ROOT).contains("ttl=");
            if (!replied) {
                return failure("目标不可达");
            }
            Double latency = parseLatency(output);
            if (latency != null) {
                return success(Map.of("latency", latency));
            }
            return failure("无法获取延迟时间");
        } catch (Exception ex) {
            log.debug("ping {} failed: {}", target, ex.getMessage());
            return failure("目标不可达");
        }
    }

    /**
     * Extracts the RTT from the ping output. The value always precedes the "ms"
     * unit, so the scan is independent of the console language.
     */
    static Double parseLatency(String output) {
        String lower = output.toLowerCase(Locale.ROOT);
        int index = lower.indexOf("ms");
        while (index >= 0) {
            int end = index;
            int start = end;
            while (start > 0 && (Character.isDigit(output.charAt(start - 1))
                    || output.charAt(start - 1) == '.')) {
                start--;
            }
            if (start < end) {
                try {
                    return Double.parseDouble(output.substring(start, end));
                } catch (NumberFormatException ignored) {
                    // keep looking
                }
            }
            index = lower.indexOf("ms", index + 2);
        }
        return null;
    }

    /** {@code GET /api/tcping}. */
    public Map<String, Object> tcpPing(String target, int port) {
        long start = System.nanoTime();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(target, port), 5000);
            double latency = (System.nanoTime() - start) / 1_000_000.0;
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("success", true);
            payload.put("latency", latency);
            return payload;
        } catch (Exception ex) {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("success", false);
            payload.put("latency", null);
            payload.put("error", "连接失败");
            return payload;
        }
    }

    // ------------------------------------------------------------------
    // dns
    // ------------------------------------------------------------------

    /** {@code GET /api/dns}. */
    public Map<String, Object> dns(String target) {
        List<Map<String, Object>> records = new ArrayList<>();
        long start = System.nanoTime();
        int[] types = {Type.A, Type.AAAA, Type.MX, Type.NS, Type.TXT};
        for (int type : types) {
            try {
                Lookup lookup = new Lookup(target, type);
                lookup.setCache(null);
                Record[] answers = lookup.run();
                if (answers == null) {
                    continue;
                }
                for (Record answer : answers) {
                    Map<String, Object> record = new LinkedHashMap<>();
                    record.put("type", Type.string(type));
                    record.put("value", answer.rdataToString());
                    records.add(record);
                }
            } catch (Exception ignored) {
                // a missing record type is normal
            }
        }
        double resolveTime = (System.nanoTime() - start) / 1_000_000.0;
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", true);
        payload.put("records", records);
        payload.put("resolveTime", resolveTime);
        return payload;
    }

    // ------------------------------------------------------------------
    // website availability
    // ------------------------------------------------------------------

    /** {@code GET /api/website}. */
    public Map<String, Object> website(String target) {
        String url = target;
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://" + url;
        }
        try {
            long start = System.nanoTime();
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                            + "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .GET()
                    .build();
            HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            double responseTime = (System.nanoTime() - start) / 1_000_000.0;

            List<String> redirects = new ArrayList<>();
            HttpResponse<?> previous = response.previousResponse().orElse(null);
            while (previous != null) {
                redirects.add(0, String.valueOf(previous.uri()));
                previous = previous.previousResponse().orElse(null);
            }

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("success", true);
            payload.put("status", response.statusCode());
            payload.put("responseTime", responseTime);
            payload.put("ssl", sslCertificateValid(URI.create(url)));
            payload.put("redirects", redirects);
            return payload;
        } catch (Exception ex) {
            return failure(String.valueOf(ex.getMessage()));
        }
    }

    private boolean sslCertificateValid(URI uri) {
        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            return false;
        }
        String host = uri.getHost();
        if (host == null) {
            return false;
        }
        try (SSLSocket socket = (SSLSocket) SSLSocketFactory.getDefault()
                .createSocket(host, 443)) {
            socket.setSoTimeout(5000);
            socket.startHandshake();
            javax.security.cert.X509Certificate[] certificates =
                    socket.getSession().getPeerCertificateChain();
            if (certificates.length == 0) {
                return false;
            }
            X509Certificate certificate = toJavaCertificate(certificates[0]);
            certificate.checkValidity();
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private X509Certificate toJavaCertificate(javax.security.cert.X509Certificate certificate) {
        try {
            java.io.ByteArrayInputStream input = new java.io.ByteArrayInputStream(certificate.getEncoded());
            return (X509Certificate) java.security.cert.CertificateFactory
                    .getInstance("X.509").generateCertificate(input);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    // ------------------------------------------------------------------
    // port scanning
    // ------------------------------------------------------------------

    /** {@code GET /api/ports?target=..&ports=80,443}. */
    public Map<String, Object> scanPorts(String target, String ports) {
        List<Integer> portList = parsePorts(ports);
        List<Map<String, Object>> results = scan(target, portList);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", true);
        payload.put("results", results);
        return payload;
    }

    /** {@code POST /scan_ports} - the shape network_test.js expects. */
    public Map<String, Object> scanPortsReport(String target, List<Integer> portList) {
        List<Map<String, Object>> results = scan(target, portList);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", true);
        payload.put("open_ports", results);
        payload.put("total_open", results.size());
        return payload;
    }

    private List<Map<String, Object>> scan(String target, List<Integer> ports) {
        List<Map<String, Object>> results = new ArrayList<>();
        ExecutorService executor = Executors.newFixedThreadPool(MAX_THREADS);
        try {
            List<Callable<Map<String, Object>>> tasks = new ArrayList<>();
            for (int port : ports) {
                tasks.add(() -> scanPort(target, port));
            }
            List<Future<Map<String, Object>>> futures = executor.invokeAll(tasks, 60, TimeUnit.SECONDS);
            for (Future<Map<String, Object>> future : futures) {
                if (future.isCancelled()) {
                    continue;
                }
                Map<String, Object> value = future.get();
                if (value != null) {
                    results.add(value);
                }
            }
        } catch (Exception ex) {
            log.debug("port scan failed: {}", ex.getMessage());
        } finally {
            executor.shutdownNow();
        }
        results.sort((a, b) -> Integer.compare((Integer) a.get("port"), (Integer) b.get("port")));
        return results;
    }

    private Map<String, Object> scanPort(String host, int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), TIMEOUT_SECONDS * 1000);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("port", port);
            result.put("state", "open");
            result.put("service", COMMON_PORTS.getOrDefault(port, "Unknown"));
            return result;
        } catch (Exception ex) {
            return null;
        }
    }

    /** Parses {@code "80,443"} and {@code "1-100"} specifications. */
    public static List<Integer> parsePorts(String ports) {
        List<Integer> portList = new ArrayList<>();
        if (ports == null || ports.isBlank()) {
            portList.add(80);
            portList.add(443);
            return portList;
        }
        for (String part : ports.split(",")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                if (trimmed.contains("-")) {
                    String[] bounds = trimmed.split("-", 2);
                    int start = Integer.parseInt(bounds[0].trim());
                    int end = Integer.parseInt(bounds[1].trim());
                    for (int port = start; port <= end && port <= 65535; port++) {
                        if (port > 0) {
                            portList.add(port);
                        }
                    }
                } else {
                    int port = Integer.parseInt(trimmed);
                    if (port > 0 && port <= 65535) {
                        portList.add(port);
                    }
                }
            } catch (NumberFormatException ignored) {
                // skip malformed entries
            }
        }
        return portList;
    }

    private static Map<String, Object> success(Map<String, Object> extra) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", true);
        payload.putAll(extra);
        return payload;
    }

    private static Map<String, Object> failure(String message) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", false);
        payload.put("error", message);
        return payload;
    }
}
