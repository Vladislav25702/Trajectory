package com.example.demo.service;

import com.example.demo.model.Skill;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class VacancyService {
    
    @Value("${apify.api.token}")
    private String apiToken;
    
    @Value("${apify.actor.id}")
    private String actorId;
    
    private final ObjectMapper mapper = new ObjectMapper();
    
    public List<Map<String, Object>> analyzeVacancies(List<Skill> mySkills, String query, int maxResults) throws Exception {
        List<String> mySkillNames = mySkills.stream()
            .map(Skill::getSkillName)
            .map(String::toLowerCase)
            .collect(Collectors.toList());
        
        List<Map<String, Object>> vacancies = searchVacancies(query, maxResults);
        List<Map<String, Object>> results = new ArrayList<>();
        
        for (Map<String, Object> vacancy : vacancies) {
            @SuppressWarnings("unchecked")
            List<String> vacancySkills = (List<String>) vacancy.get("skills");
            List<String> matched = new ArrayList<>();
            List<String> missing = new ArrayList<>();
            
            for (String vSkill : vacancySkills) {
                String vSkillLower = vSkill.toLowerCase();
                boolean found = mySkillNames.stream()
                    .anyMatch(mySkill -> mySkill.contains(vSkillLower) || vSkillLower.contains(mySkill));
                if (found) matched.add(vSkill);
                else missing.add(vSkill);
            }
            
            double matchPercent = vacancySkills.isEmpty() ? 0 : (double) matched.size() / vacancySkills.size() * 100;
            
            Map<String, Object> result = new HashMap<>();
            result.put("title", vacancy.get("title"));
            result.put("company", vacancy.get("company"));
            result.put("salary", vacancy.get("salary"));
            result.put("url", vacancy.get("url"));
            result.put("matchPercent", Math.round(matchPercent));
            result.put("matchedSkills", matched);
            result.put("missingSkills", missing);
            result.put("totalSkills", vacancySkills.size());
            results.add(result);
        }
        return results;
    }
    
    private List<Map<String, Object>> searchVacancies(String query, int maxResults) throws Exception {
        if (apiToken == null || apiToken.isEmpty()) {
            throw new RuntimeException("Apify token не указан в application.properties");
        }
        
        String apiUrl = "https://api.apify.com/v2/acts/" + actorId + "/run-sync-get-dataset-items?token=" + apiToken;
        
        Map<String, Object> input = new HashMap<>();
        input.put("searchQuery", query);
        input.put("areaIds", new String[]{"113"});
        input.put("maxResults", maxResults);
        input.put("includeJobDetails", true);
        input.put("responseFormat", "concise");
        
        String jsonInput = mapper.writeValueAsString(input);
        
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpPost request = new HttpPost(apiUrl);
            request.setHeader("Content-Type", "application/json");
            request.setEntity(new StringEntity(jsonInput));
            
            try (CloseableHttpResponse response = client.execute(request)) {
                String responseBody = EntityUtils.toString(response.getEntity());
                JsonNode root = mapper.readTree(responseBody);
                List<Map<String, Object>> vacancies = new ArrayList<>();
                
                if (root.isArray()) {
                    for (JsonNode item : root) {
                        Map<String, Object> vacancy = new HashMap<>();
                        vacancy.put("title", item.path("title").asText());
                        vacancy.put("company", item.path("companyName").asText());
                        vacancy.put("url", item.path("jobUrl").asText());
                        
                        List<String> skills = new ArrayList<>();
                        for (JsonNode skill : item.path("skills")) {
                            skills.add(skill.asText());
                        }
                        vacancy.put("skills", skills);
                        
                        String salary = "";
                        if (item.path("salaryMin").asDouble() > 0 && item.path("salaryMax").asDouble() > 0) {
                            salary = item.path("salaryMin").asInt() + " - " + item.path("salaryMax").asInt() + " ₽";
                        }
                        vacancy.put("salary", salary);
                        vacancies.add(vacancy);
                    }
                }
                return vacancies;
            }
        }
    }


}