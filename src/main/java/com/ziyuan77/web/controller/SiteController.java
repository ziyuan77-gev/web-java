package com.ziyuan77.web.controller;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Site level helpers: static verification files, the latency endpoint, the
 * download/crawl proxy, the password generator and the network diagnostics APIs.
 */
@Controller
public class SiteController {

    private static final Logger log = LoggerFactory.getLogger(SiteController.class);

    private static final String NUMBERS = "0123456789";
    private static final String LETTERS = "abcdefghijklmnopqrstuvwxyz";
    private static final String SYMBOLS = "!@#$%^&*()-_+=[]{}|;:,.<>?/~`";

    private final com.ziyuan77.web.service.NetworkService networkService;
    private final com.ziyuan77.web.service.NetworkQuotaService quotaService;
    private final com.ziyuan77.web.service.GeoLocationService geoLocationService;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public SiteController(com.ziyuan77.web.service.NetworkService networkService,
                          com.ziyuan77.web.service.NetworkQuotaService quotaService,
                          com.ziyuan77.web.service.GeoLocationService geoLocationService) {
        this.networkService = networkService;
        this.quotaService = quotaService;
        this.geoLocationService = geoLocationService;
    }

    // ------------------------------------------------------------------
    // tiny endpoints
    // ------------------------------------------------------------------

    /**
     * {@code /ping} answers {@code 204} for the latency probe used by index.html;
     * browsers navigating to the same URL get the network test page (the Flask
     * implementation registered both routes on this path, so only the 204 one was
     * reachable).
     */
    @GetMapping("/ping")
    public Object ping(@RequestHeader(value = "Accept", required = false) String accept) {
        if (accept != null && accept.contains("text/html")) {
            return "network_test";
        }
        return ResponseEntity.noContent().build();
    }

    /** {@code POST /speedtest} - the upload speed probe just needs a 200. */
    @PostMapping("/speedtest")
    public ResponseEntity<Void> speedtest() {
        return ResponseEntity.ok().build();
    }

    @GetMapping("/favicon.ico")
    public ResponseEntity<ClassPathResource> favicon() {
        return ResponseEntity.ok()
                .contentType(MediaType.valueOf("image/vnd.microsoft.icon"))
                .body(new ClassPathResource("static/favicon.ico"));
    }

    @GetMapping("/robots.txt")
    public ResponseEntity<ClassPathResource> robots() {
        return textFile("robots.txt", MediaType.TEXT_PLAIN);
    }

    @GetMapping("/BingSiteAuth.xml")
    public ResponseEntity<ClassPathResource> bingAuth() {
        return textFile("BingSiteAuth.xml", MediaType.APPLICATION_XML);
    }

    @GetMapping("/sitemap_location.xml")
    public ResponseEntity<ClassPathResource> sitemap() {
        return textFile("sitemap_location.xml", MediaType.APPLICATION_XML);
    }

    @GetMapping("/tencent14469080315895846531.txt")
    public ResponseEntity<ClassPathResource> tencent() {
        return textFile("tencent14469080315895846531.txt", MediaType.TEXT_PLAIN);
    }

    private ResponseEntity<ClassPathResource> textFile(String name, MediaType type) {
        return ResponseEntity.ok().contentType(type)
                .body(new ClassPathResource("static/" + name));
    }

    // ------------------------------------------------------------------
    // password generator
    // ------------------------------------------------------------------

    @GetMapping("/password")
    public String passwordPage() {
        return "password";
    }

    @PostMapping("/password")
    @ResponseBody
    public ResponseEntity<Object> generatePassword(@RequestBody(required = false) Map<String, Object> body) {
        int length = 16;
        Object rawLength = body == null ? null : body.get("length");
        if (rawLength != null) {
            try {
                length = Integer.parseInt(String.valueOf(rawLength).trim());
            } catch (NumberFormatException ignored) {
                length = 16;
            }
        }
        boolean numbers = body != null && "true".equals(String.valueOf(body.get("num")));
        boolean letters = body != null && "true".equals(String.valueOf(body.get("letter")));
        boolean symbols = body != null && "true".equals(String.valueOf(body.get("symbol")));
        String required = body == null || body.get("requiredChars") == null
                ? "" : String.valueOf(body.get("requiredChars"));

        if (required.length() > length) {
            return ResponseEntity.badRequest().body(Map.of("error", "必须包含的字符长度超过密码总长度"));
        }
        StringBuilder pool = new StringBuilder();
        if (numbers) {
            pool.append(NUMBERS);
        }
        if (letters) {
            pool.append(LETTERS);
        }
        if (symbols) {
            pool.append(SYMBOLS);
        }
        if (pool.length() == 0) {
            return ResponseEntity.badRequest().body(Map.of("error", "请至少选择一个字符集（数字、字母或符号）"));
        }
        return ResponseEntity.ok(Map.of("password", buildPassword(length, required, pool.toString())));
    }

    /**
     * Repeats the random draw until no character occurs more than twice, exactly
     * like the Python implementation, with a bounded number of attempts so a tiny
     * character pool cannot spin forever.
     */
    private String buildPassword(int length, String required, String pool) {
        Random random = new Random();
        for (int attempt = 0; attempt < 200; attempt++) {
            StringBuilder password = new StringBuilder(required);
            int remaining = length - required.length();
            for (int i = 0; i < remaining; i++) {
                password.append(pool.charAt(random.nextInt(pool.length())));
            }
            Map<Character, Integer> counts = new LinkedHashMap<>();
            for (int i = required.length(); i < password.length(); i++) {
                counts.merge(password.charAt(i), 1, Integer::sum);
            }
            if (counts.values().stream().allMatch(count -> count <= 2)) {
                return password.toString();
            }
        }
        // fall back to the last attempt for degenerate pools (e.g. 1 character)
        StringBuilder password = new StringBuilder(required);
        int remaining = Math.max(0, length - required.length());
        for (int i = 0; i < remaining; i++) {
            password.append(pool.charAt(random.nextInt(pool.length())));
        }
        return password.toString();
    }

    // ------------------------------------------------------------------
    // download / crawl proxy
    // ------------------------------------------------------------------

    /** {@code POST /download} - streams the remote file back as an attachment. */
    @PostMapping("/download")
    public ResponseEntity<Object> download(@RequestBody(required = false) Map<String, Object> body) {
        String url = body == null || body.get("url") == null ? null : String.valueOf(body.get("url"));
        if (url == null || url.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "No URL provided"));
        }
        Path temp = null;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(30))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                            + "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .GET()
                    .build();
            HttpResponse<InputStream> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() != 200) {
                return ResponseEntity.badRequest().body(Map.of("error", "Failed to download directly"));
            }
            temp = Files.createTempFile("download-", ".bin");
            try (InputStream input = response.body()) {
                Files.copy(input, temp, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            InputStream stream = new DeletingFileInputStream(temp);
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"downloaded_file\"")
                    .body(new InputStreamResource(stream));
        } catch (Exception ex) {
            log.error("Download error: {}", ex.getMessage());
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (Exception ignored) {
                    // nothing we can do
                }
            }
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", String.valueOf(ex.getMessage())));
        }
    }

    /** {@code POST /crawl} - returns the first 1000 characters of a page. */
    @PostMapping("/crawl")
    public ResponseEntity<Object> crawl(@RequestBody(required = false) Map<String, Object> body) {
        String url = body == null || body.get("url") == null ? null : String.valueOf(body.get("url"));
        if (url == null || url.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "No URL provided"));
        }
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                            + "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return ResponseEntity.badRequest().body(Map.of("error", "Failed to crawl the URL"));
            }
            String content = response.body();
            return ResponseEntity.ok(Map.of("content",
                    content.length() > 1000 ? content.substring(0, 1000) : content));
        } catch (Exception ex) {
            log.error("Crawl error: {}", ex.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", String.valueOf(ex.getMessage())));
        }
    }

    // ------------------------------------------------------------------
    // network diagnostics
    // ------------------------------------------------------------------

    @GetMapping("/api/ping")
    @ResponseBody
    public Map<String, Object> apiPing(@RequestParam(value = "target", required = false) String target,
                                       HttpServletRequest request) {
        if (target == null || target.isBlank()) {
            return Map.of("success", false, "error", "缺少目标地址");
        }
        if (!consumeQuota(request)) {
            return quotaExceeded();
        }
        return networkService.ping(target);
    }

    @GetMapping("/api/tcping")
    @ResponseBody
    public Map<String, Object> apiTcping(@RequestParam(value = "target", required = false) String target,
                                         @RequestParam(value = "port", defaultValue = "80") int port,
                                         HttpServletRequest request) {
        if (!consumeQuota(request)) {
            return quotaExceeded();
        }
        return networkService.tcpPing(target, port);
    }

    @GetMapping("/api/dns")
    @ResponseBody
    public Map<String, Object> apiDns(@RequestParam(value = "target", required = false) String target,
                                      HttpServletRequest request) {
        if (target == null || target.isBlank()) {
            return Map.of("success", false, "error", "缺少目标地址");
        }
        if (!consumeQuota(request)) {
            return quotaExceeded();
        }
        return networkService.dns(target);
    }

    @GetMapping("/api/website")
    @ResponseBody
    public Map<String, Object> apiWebsite(@RequestParam(value = "target", required = false) String target,
                                          HttpServletRequest request) {
        if (target == null || target.isBlank()) {
            return Map.of("success", false, "error", "缺少目标地址");
        }
        if (!consumeQuota(request)) {
            return quotaExceeded();
        }
        return networkService.website(target);
    }

    @GetMapping("/api/ports")
    @ResponseBody
    public Map<String, Object> apiPorts(@RequestParam(value = "target", required = false) String target,
                                        @RequestParam(value = "ports", defaultValue = "80,443") String ports,
                                        HttpServletRequest request) {
        if (target == null || target.isBlank()) {
            return Map.of("success", false, "error", "缺少目标地址");
        }
        if (!consumeQuota(request)) {
            return quotaExceeded();
        }
        return networkService.scanPorts(target, ports);
    }

    /** {@code POST /scan_ports} - used by network_test.js. */
    @PostMapping("/scan_ports")
    @ResponseBody
    public Map<String, Object> scanPorts(@RequestBody(required = false) Map<String, Object> body,
                                         HttpServletRequest request) {
        String host = body == null || body.get("host") == null ? null : String.valueOf(body.get("host"));
        if (host == null || host.isBlank()) {
            return Map.of("success", false, "error", "缺少目标主机");
        }
        if (!consumeQuota(request)) {
            return quotaExceeded();
        }
        List<Integer> ports = com.ziyuan77.web.service.NetworkService.parsePorts(
                "21,22,23,25,53,80,110,143,443,445,3306,3389,5432,6379,8080");
        return networkService.scanPortsReport(host, ports);
    }

    /** {@code POST /text_analyzer/sentiment} - kept as the static demo payload. */
    @PostMapping("/text_analyzer/sentiment")
    @ResponseBody
    public Map<String, Object> sentiment(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("positive", 0.6);
        payload.put("negative", 0.2);
        payload.put("neutral", 0.2);
        payload.put("intensity", 0.8);
        return payload;
    }

    private boolean consumeQuota(HttpServletRequest request) {
        String ip = geoLocationService.visitorIp(request.getHeader("X-Forwarded-For"),
                request.getRemoteAddr());
        Object admin = request.getSession().getAttribute("is_admin");
        return quotaService.consume(ip, Boolean.TRUE.equals(admin));
    }

    private Map<String, Object> quotaExceeded() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", false);
        payload.put("error", "已达到今日测试次数上限");
        return payload;
    }

    /** Deletes the temporary download file as soon as the response is written. */
    private static final class DeletingFileInputStream extends java.io.FilterInputStream {
        private final Path path;

        private DeletingFileInputStream(Path path) throws java.io.IOException {
            super(Files.newInputStream(path));
            this.path = path;
        }

        @Override
        public void close() throws java.io.IOException {
            try {
                super.close();
            } finally {
                Files.deleteIfExists(path);
            }
        }
    }
}
