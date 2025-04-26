package com.example.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.client.RestTemplate;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Controller
public class HomeController {

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @GetMapping("/")
    public String home(Model model, HttpServletRequest request) {
        String ip = getClientIp(request);
        String currentTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        
        try {
            String apiUrl = "http://ip-api.com/json/" + ip;
            String response = restTemplate.getForObject(apiUrl, String.class);
            JsonNode jsonNode = objectMapper.readTree(response);
            
            String country = jsonNode.get("country").asText();
            String city = jsonNode.get("city").asText();
            
            model.addAttribute("ip", ip);
            model.addAttribute("time", currentTime);
            model.addAttribute("country", country);
            model.addAttribute("city", city);
        } catch (Exception e) {
            model.addAttribute("ip", ip);
            model.addAttribute("time", currentTime);
            model.addAttribute("country", "未知");
            model.addAttribute("city", "未知");
        }
        
        return "home";
    }
    
    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            return xForwardedFor.split(",")[0];
        }
        return request.getRemoteAddr();
    }
} 