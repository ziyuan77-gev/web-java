package com.ziyuan77.web;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders every page of the site and verifies that Thymeleaf can process the
 * templates and that the static assets are reachable.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PageRenderTest {

    private static final List<String> PAGES = List.of(
            "/index", "/update", "/projects", "/tools", "/text", "/text_processor",
            "/feedback", "/download/index", "/download", "/ssh_commands", "/cmd_commands",
            "/web", "/win11", "/ground", "/ground1", "/ground2", "/ground3", "/github",
            "/github_miaobox", "/github_chat", "/gomoku", "/xiangqi", "/checkers", "/go",
            "/text_analyzer", "/text_replacer", "/word_counter", "/character_counter",
            "/ascii", "/morse_code", "/roman_numerals", "/translate", "/markdown_editor",
            "/notepad", "/simple_todo", "/base64_encoder", "/binary_converter", "/encoding",
            "/html_formatter", "/css_minifier", "/js_minifier", "/json", "/regex", "/diff",
            "/hash", "/crontab", "/uuid_generator", "/qrcode", "/temperature_converter",
            "/length_converter", "/weight_converter", "/volume_converter", "/area_converter",
            "/speed_converter", "/time_converter", "/angle_converter", "/pressure_converter",
            "/energy_converter", "/power_converter", "/unit", "/bmi_calculator",
            "/tip_calculator", "/age_calculator", "/date", "/random_number", "/calculator",
            "/math", "/stopwatch", "/timer", "/worldtime", "/excel", "/paint", "/transition",
            "/image", "/palette", "/color_picker", "/svg", "/ip", "/network_test", "/password",
            "/register", "/login", "/admin/login", "/daily");

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void everyPageRenders() {
        for (String page : PAGES) {
            ResponseEntity<String> response = restTemplate.getForEntity(page, String.class);
            assertThat(response.getStatusCode())
                    .as("status of %s", page)
                    .isEqualTo(HttpStatus.OK);
            assertThat(response.getBody())
                    .as("body of %s", page)
                    .isNotNull()
                    .contains("</html>");
        }
    }

    @Test
    void homePageShowsVisitorInformation() {
        ResponseEntity<String> response = restTemplate.getForEntity("/", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody())
                .contains("id=\"current-time\"")
                .contains("127.0.0.1 (来自本地网络)");
    }

    @Test
    void staticAssetsAreServed() {
        assertThat(restTemplate.getForEntity("/static/css/index.css", String.class)
                .getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(restTemplate.getForEntity("/static/js/socket-shim.js", String.class)
                .getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(restTemplate.getForEntity("/favicon.ico", byte[].class)
                .getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(restTemplate.getForEntity("/robots.txt", String.class)
                .getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void latencyProbeAnswersNoContent() {
        ResponseEntity<Void> response = restTemplate.getForEntity("/ping", Void.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    void unknownPageReturnsJson404() {
        ResponseEntity<String> response = restTemplate.getForEntity("/does-not-exist", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).contains("Page not found");
    }
}
