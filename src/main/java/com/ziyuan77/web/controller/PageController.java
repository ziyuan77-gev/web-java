package com.ziyuan77.web.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;

import com.ziyuan77.web.service.GeoLocationService;

import jakarta.servlet.http.HttpServletRequest;

/**
 * All the "render_template(...)" pages of the Flask application.  Every route
 * below is listed in the same order as in {@code app/routes.py} so the two
 * implementations can be compared side by side.
 */
@Controller
public class PageController {

    private static final Logger log = LoggerFactory.getLogger(PageController.class);

    private final GeoLocationService geoLocationService;

    public PageController(GeoLocationService geoLocationService) {
        this.geoLocationService = geoLocationService;
    }

    // ------------------------------------------------------------------
    // home / content
    // ------------------------------------------------------------------

    @GetMapping("/")
    public String index(Model model,
                        @RequestHeader(value = "X-Forwarded-For", required = false) String forwardedFor,
                        HttpServletRequest request) {
        String visitorIp = geoLocationService.visitorIp(forwardedFor, request.getRemoteAddr());
        model.addAttribute("currentTime", geoLocationService.currentTime());
        model.addAttribute("visitorIp", visitorIp);
        model.addAttribute("location", geoLocationService.location(visitorIp));
        return "index";
    }

    @GetMapping("/daily")
    public String daily() {
        return "daily";
    }

    @GetMapping("/index")
    public String loading() {
        return "loading";
    }

    @GetMapping("/update")
    public String update() {
        return "update";
    }

    @GetMapping("/projects")
    public String projects() {
        return "projects";
    }

    @GetMapping("/tools")
    public String tools() {
        return "tools";
    }

    @GetMapping("/text")
    public String text() {
        return "text";
    }

    @GetMapping("/text_processor")
    public String textProcessor() {
        return "text_processor";
    }

    @GetMapping("/feedback")
    public String feedback() {
        return "feedback";
    }

    @GetMapping("/download/index")
    public String downloadIndex() {
        return "download";
    }

    // ------------------------------------------------------------------
    // documentation pages
    // ------------------------------------------------------------------

    @GetMapping("/ssh_commands")
    public String sshCommands() {
        log.debug("Rendering ssh_commands.html");
        return "ssh_commands";
    }

    @GetMapping("/cmd_commands")
    public String cmdCommands() {
        return "cmd_commands";
    }

    @GetMapping("/web")
    public String web() {
        return "web";
    }

    @GetMapping("/win11")
    public String win11() {
        return "win11";
    }

    @GetMapping("/ground")
    public String ground() {
        return "ground";
    }

    @GetMapping("/ground1")
    public String ground1() {
        return "ground1";
    }

    @GetMapping("/ground2")
    public String ground2() {
        return "ground2";
    }

    @GetMapping("/ground3")
    public String ground3() {
        return "ground3";
    }

    @GetMapping("/github")
    public String github() {
        return "github";
    }

    @GetMapping("/github_miaobox")
    public String githubMiaobox() {
        return "github_miaobox";
    }

    @GetMapping("/github_chat")
    public String githubChat() {
        return "github_chat";
    }

    // ------------------------------------------------------------------
    // games
    // ------------------------------------------------------------------

    @GetMapping("/gomoku")
    public String gomoku() {
        return "gomoku";
    }

    @GetMapping("/xiangqi")
    public String xiangqi() {
        return "xiangqi";
    }

    @GetMapping("/checkers")
    public String checkers() {
        return "checkers";
    }

    @GetMapping("/go")
    public String go() {
        return "go";
    }

    // ------------------------------------------------------------------
    // text / conversion tools
    // ------------------------------------------------------------------

    @GetMapping("/text_analyzer")
    public String textAnalyzer() {
        return "text_analyzer";
    }

    @GetMapping("/text_replacer")
    public String textReplacer() {
        return "text_replacer";
    }

    @GetMapping("/word_counter")
    public String wordCounter() {
        return "word_counter";
    }

    @GetMapping("/character_counter")
    public String characterCounter() {
        return "character_counter";
    }

    @GetMapping("/ascii")
    public String asciiArt() {
        return "ascii_art";
    }

    @GetMapping("/morse_code")
    public String morseCode() {
        return "morse_code";
    }

    @GetMapping("/roman_numerals")
    public String romanNumerals() {
        return "roman_numerals";
    }

    @GetMapping("/translate")
    public String translator() {
        return "translator";
    }

    @GetMapping("/markdown_editor")
    public String markdownEditor() {
        return "markdown_editor";
    }

    @GetMapping("/notepad")
    public String notepad() {
        return "notepad";
    }

    @GetMapping("/simple_todo")
    public String simpleTodo() {
        return "simple_todo";
    }

    @GetMapping("/base64_encoder")
    public String base64Encoder() {
        return "base64_encoder";
    }

    @GetMapping("/binary_converter")
    public String binaryConverter() {
        return "binary_converter";
    }

    @GetMapping("/encoding")
    public String encodingConverter() {
        return "encoding_converter";
    }

    @GetMapping("/html_formatter")
    public String htmlFormatter() {
        return "html_formatter";
    }

    @GetMapping("/css_minifier")
    public String cssMinifier() {
        return "css_minifier";
    }

    @GetMapping("/js_minifier")
    public String jsMinifier() {
        return "js_minifier";
    }

    @GetMapping("/json")
    public String jsonFormatter() {
        return "json_formatter";
    }

    @GetMapping("/regex")
    public String regexTester() {
        return "regex_tester";
    }

    @GetMapping("/diff")
    public String textDiff() {
        return "text_diff";
    }

    @GetMapping("/hash")
    public String hashCalculator() {
        return "hash_calculator";
    }

    @GetMapping("/crontab")
    public String crontabGenerator() {
        return "crontab_generator";
    }

    @GetMapping("/uuid_generator")
    public String uuidGenerator() {
        return "uuid_generator";
    }

    @GetMapping("/qrcode")
    public String qrcodeGenerator() {
        return "qrcode_generator";
    }

    // ------------------------------------------------------------------
    // unit / number tools
    // ------------------------------------------------------------------

    @GetMapping("/temperature_converter")
    public String temperatureConverter() {
        return "temperature_converter";
    }

    @GetMapping("/length_converter")
    public String lengthConverter() {
        return "length_converter";
    }

    @GetMapping("/weight_converter")
    public String weightConverter() {
        return "weight_converter";
    }

    @GetMapping("/volume_converter")
    public String volumeConverter() {
        return "volume_converter";
    }

    @GetMapping("/area_converter")
    public String areaConverter() {
        return "area_converter";
    }

    @GetMapping("/speed_converter")
    public String speedConverter() {
        return "speed_converter";
    }

    @GetMapping("/time_converter")
    public String timeConverter() {
        return "time_converter";
    }

    @GetMapping("/angle_converter")
    public String angleConverter() {
        return "angle_converter";
    }

    @GetMapping("/pressure_converter")
    public String pressureConverter() {
        return "pressure_converter";
    }

    @GetMapping("/energy_converter")
    public String energyConverter() {
        return "energy_converter";
    }

    @GetMapping("/power_converter")
    public String powerConverter() {
        return "power_converter";
    }

    @GetMapping("/unit")
    public String unitConverter() {
        return "unit_converter";
    }

    @GetMapping("/bmi_calculator")
    public String bmiCalculator() {
        return "bmi_calculator";
    }

    @GetMapping("/tip_calculator")
    public String tipCalculator() {
        return "tip_calculator";
    }

    @GetMapping("/age_calculator")
    public String ageCalculator() {
        return "age_calculator";
    }

    @GetMapping("/date")
    public String dateCalculator() {
        return "date_calculator";
    }

    @GetMapping("/random_number")
    public String randomNumber() {
        return "random_number";
    }

    @GetMapping("/calculator")
    public String calculator() {
        return "calculator";
    }

    @GetMapping("/math")
    public String math() {
        return "math";
    }

    @GetMapping("/stopwatch")
    public String stopwatch() {
        return "stopwatch";
    }

    @GetMapping("/timer")
    public String timer() {
        return "timer";
    }

    @GetMapping("/worldtime")
    public String worldtime() {
        return "worldtime";
    }

    @GetMapping("/excel")
    public String excel() {
        return "excel_if";
    }

    @GetMapping("/download")
    public String downloadPage() {
        return "download";
    }

    // ------------------------------------------------------------------
    // graphics / other
    // ------------------------------------------------------------------

    @GetMapping("/paint")
    public String paint() {
        return "paint";
    }

    @GetMapping("/transition")
    public String transition() {
        return "transition";
    }

    @GetMapping("/image")
    public String imageProcessor() {
        return "image_processor";
    }

    @GetMapping("/palette")
    public String colorPalette() {
        return "color_palette";
    }

    @GetMapping("/color_picker")
    public String colorPicker() {
        return "color_picker";
    }

    @GetMapping("/svg")
    public String svgEditor() {
        return "svg_editor";
    }

    @GetMapping("/ip")
    public String ipLookup() {
        return "ip_lookup";
    }

    @GetMapping("/network_test")
    public String networkTest() {
        return "network_test";
    }
}
