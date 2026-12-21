package com.example.demo.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class MlClientService {

    private static final String ML_URL = "http://localhost:5000/extract";
    private final ObjectMapper mapper = new ObjectMapper();

    public List<String> extractSkills(String text) {
        List<String> skills = new ArrayList<>();
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpPost request = new HttpPost(ML_URL);
            request.setHeader("Content-Type", "application/json");

            Map<String, String> body = Map.of("text", text);
            request.setEntity(new StringEntity(mapper.writeValueAsString(body)));

            try (CloseableHttpResponse response = client.execute(request)) {
                String responseBody = EntityUtils.toString(response.getEntity());
                JsonNode root = mapper.readTree(responseBody);
                
                for (JsonNode skill : root.path("skills")) {
                    skills.add(skill.asText());
                }
            }
        } catch (Exception e) {
            System.err.println("⚠️ Python ML-сервис недоступен: " + e.getMessage());
            // Если Python упал, возвращаем пустой список, чтобы система не сломалась
        }
        return skills;
    }
}