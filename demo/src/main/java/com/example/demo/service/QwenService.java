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

import java.util.*;

@Service
public class QwenService {

    private static final String OLLAMA_URL = "http://localhost:11434/api/generate";
    private static final String MODEL = "qwen2.5:7b";
    private final ObjectMapper mapper = new ObjectMapper();

    public String askQwen(String prompt) throws Exception {
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpPost request = new HttpPost(OLLAMA_URL);
            request.setHeader("Content-Type", "application/json");

            Map<String, Object> body = new HashMap<>();
            body.put("model", MODEL);
            body.put("prompt", prompt);
            body.put("stream", false);
            body.put("options", Map.of(
                    "temperature", 0.2,
                    "top_p", 0.9,
                    "num_predict", 300
            ));

            request.setEntity(new StringEntity(mapper.writeValueAsString(body)));

            try (CloseableHttpResponse response = client.execute(request)) {
                String responseBody = EntityUtils.toString(response.getEntity());
                JsonNode root = mapper.readTree(responseBody);
                return root.path("response").asText();
            }
        }
    }

 
    public List<String> extractSkillsFromRPDBlock(String blockText) throws Exception {
        String snippet = blockText.length() > 4000
                ? blockText.substring(0, 4000)
                : blockText;

        String prompt = """
            Извлеки конкретные навыки студента из фрагмента рабочей программы.

            СТРОГИЕ ПРАВИЛА:
            1. Только навыки, один на строку
            2. Начинай каждый с "- "
            3. На русском языке
            4. Без "**", "##", "```", без пояснений
            5. Максимум 70 символов на навык
            6. От 3 до 7 навыков

            ПРИМЕР:
            - Разработка REST API на Java Spring
            - Написание SQL запросов (JOIN, GROUP BY)
            - Работа с Docker контейнерами

            ФРАГМЕНТ:
            """ + snippet;

        String response = askQwen(prompt);
        return cleanSkills(response);
    }


    private List<String> cleanSkills(String response) {
        List<String> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        for (String line : response.split("\n")) {
            line = line.trim();

            boolean hasBullet = line.startsWith("-") || line.startsWith("•") || line.startsWith("*");
            if (!hasBullet) continue;

            line = line.replaceFirst("^[-•*]\\s*", "");
            line = line.replaceAll("\\*\\*", "");
            line = line.replaceAll("^#+\\s*", "");

            if (line.isEmpty()) continue;
            if (line.length() < 10) continue;
            if (line.length() > 120) continue;
            if (line.contains("?????")) continue;
            if (line.contains("...")) continue;

            String lower = line.toLowerCase();
            if (lower.startsWith("проект")) continue;
            if (lower.startsWith("задач")) continue;
            if (lower.startsWith("цель")) continue;
            if (lower.startsWith("описан")) continue;
            if (lower.startsWith("требован")) continue;
            if (lower.startsWith("вот ")) continue;

            boolean hasCyrillic = line.matches(".*[а-яА-Я].*");
            boolean hasLatin = line.matches(".*[a-zA-Z].*");
            if (!hasCyrillic && !hasLatin) continue;

            String key = lower.trim();
            if (seen.contains(key)) continue;
            seen.add(key);

            result.add(line);
        }

        if (result.size() > 7) {
            result = result.subList(0, 7);
        }

        return result;
    }

     public Map<String, List<String>> matchSkills(List<String> vacancySkills, List<String> studyPlanSkills) throws Exception {
        StringBuilder numberedVacancy = new StringBuilder();
        for (int i = 0; i < vacancySkills.size(); i++) {
            numberedVacancy.append(i).append(": ").append(vacancySkills.get(i)).append("\n");
        }

                String prompt = """
            У студента в учебном плане изучены следующие темы:
            - %s

            Требования из вакансии:
            %s

            Выбери номера требований из вакансии (0..%d), которые реально покрываются учебным планом:
            1. Засчитывай требование, если технология прямо упомянута в плане ИЛИ в плане изучена её прямая программная основа:
               - серверная разработка / REST API на Java -> покрывает Spring, Spring Boot, Spring Data, Spring Security, Spring Web;
               - работа с БД из Java / ORM -> покрывает Hibernate и JPA;
               - SQL и реляционные БД -> покрывает PostgreSQL / MySQL;
               - модульное или интеграционное тестирование на Java -> покрывает JUnit 5, Testcontainers.
            2. НЕ засчитывай сложные инфраструктурные и DevOps-инструменты (Kubernetes, Docker, CI/CD, Linux, брокеры сообщений Kafka/RabbitMQ, кэш Redis), если в учебном плане нет прямого упоминания самой технологии или её явного аналога (общие слова "сопровождение ПО", "разработка ПО" или "сетевые модели" НЕ покрывают Kubernetes, Docker и CI/CD).

            Верни ТОЛЬКО JSON с массивом номеров:
            {"matched":}
            """.formatted(
                String.join("\n- ", studyPlanSkills),
                numberedVacancy.toString(),
                vacancySkills.size() - 1
        );

        String jsonResponse = askQwenJson(prompt);
        System.out.println("  [Qwen raw JSON]: " + jsonResponse);

        JsonNode root = mapper.readTree(jsonResponse);
        Set<Integer> matchedIndices = new HashSet<>();

        // Читаем массив чисел из ключа "matched" (или "matched_indices", если модель назовёт так)
        JsonNode arrayNode = root.has("matched") ? root.get("matched") : root.get("matched_indices");
        if (arrayNode != null && arrayNode.isArray()) {
            for (JsonNode node : arrayNode) {
                int idx = node.asInt(-1);
                if (idx >= 0 && idx < vacancySkills.size()) {
                    matchedIndices.add(idx);
                }
            }
        }

        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();

        for (int i = 0; i < vacancySkills.size(); i++) {
            if (matchedIndices.contains(i)) {
                matched.add(vacancySkills.get(i));
            } else {
                missing.add(vacancySkills.get(i));
            }
        }

        return Map.of("matched", matched, "missing", missing);
    }

    private String askQwenJson(String prompt) throws Exception {
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpPost request = new HttpPost(OLLAMA_URL);
            request.setHeader("Content-Type", "application/json; charset=UTF-8");

            Map<String, Object> body = new HashMap<>();
            body.put("model", MODEL);
            body.put("prompt", prompt);
            body.put("format", "json");
            body.put("stream", false);
            body.put("options", Map.of(
                    "temperature", 0.0,
                    "seed", 42,
                    "num_predict", 400
            ));

            request.setEntity(new StringEntity(
                    mapper.writeValueAsString(body),
                    java.nio.charset.StandardCharsets.UTF_8
            ));

            try (CloseableHttpResponse response = client.execute(request)) {
                String responseBody = EntityUtils.toString(
                        response.getEntity(),
                        java.nio.charset.StandardCharsets.UTF_8
                );
                JsonNode root = mapper.readTree(responseBody);
                return root.path("response").asText();
            }
        }
    }
}