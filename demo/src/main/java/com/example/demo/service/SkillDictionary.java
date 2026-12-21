package com.example.demo.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.*;

@Service
public class SkillDictionary {

    private final Map<String, Map<String, Object>> dictionary = new HashMap<>();
    private final Map<String, List<String>> relatedSkills = new HashMap<>();

    @PostConstruct
    public void init() {
        try {
            ObjectMapper mapper = new ObjectMapper();
            InputStream is = new ClassPathResource("skills_dictionary.json").getInputStream();
            dictionary.putAll(mapper.readValue(is, new TypeReference<>() {}));

            // Заполняем карту связей
            for (Map.Entry<String, Map<String, Object>> entry : dictionary.entrySet()) {
                String canonical = entry.getKey();
                List<String> related = (List<String>) entry.getValue().get("related");
                if (related != null) {
                    relatedSkills.put(canonical, related);
                }
            }
            System.out.println("✅ Словарь навыков загружен. Связей: " + relatedSkills.size());
        } catch (Exception e) {
            System.err.println("❌ Ошибка загрузки словаря: " + e.getMessage());
        }
    }

    public List<String> getRelated(String skill) {
        return relatedSkills.getOrDefault(skill.toLowerCase(), Collections.emptyList());
    }
}