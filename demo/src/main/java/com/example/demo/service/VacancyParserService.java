package com.example.demo.service;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class VacancyParserService {

    @Autowired
    private QwenService qwenService;

    public List<String> extractSkillsFromInput(String input) throws Exception {
        String textToAnalyze = input;

        if (isUrl(input)) {
            System.out.println("🔗 Загрузка вакансии по ссылке: " + input);
            Document doc = Jsoup.connect(input)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .timeout(10000)
                    .get();

            // Берём только описание вакансии и теги навыков (без похожих вакансий и футера)
            String description = doc.select("[data-qa=vacancy-description]").text();
            String keySkills = String.join(", ", doc.select("[data-qa=skills-element]").eachText());

            if (!description.isEmpty() || !keySkills.isEmpty()) {
                textToAnalyze = "Описание вакансии:\n" + description + "\n\nКлючевые навыки:\n" + keySkills;
            } else {
                // Fallback для других сайтов (не hh.ru)
                textToAnalyze = doc.body().text();
            }
        }

        if (textToAnalyze.length() > 10000) {
            textToAnalyze = textToAnalyze.substring(0, 10000);
        }

        System.out.println("📄 Текст для анализа (" + textToAnalyze.length() + " символов)");
        return extractSkillsWithLLM(textToAnalyze);
    }

    private List<String> extractSkillsWithLLM(String text) throws Exception {
        String prompt = """
            Ты — IT-рекрутер. Извлеки из текста вакансии ТОЛЬКО технические навыки (hard skills), которые требуются от кандидата.

            СТРОГИЕ ПРАВИЛА:
            1. Строго один навык на строку, начинай каждую строку с "- ".
            2. НЕ объединяй несколько технологий в одну строку через скобки или запятые! Разделяй их на отдельные строки (например: вместо "Spring (Boot, Data, Security)" пиши отдельно "- Spring Boot", "- Spring Data", "- Spring Security").
            3. Только конкретные технологии, языки, фреймворки, базы данных и инструменты.
            4. Игнорируй soft skills (коммуникабельность, ответственность), опыт работы, образование, условия и зарплату.
            5. Без пояснений и заголовков, только список.
            6. Максимум 20 навыков.

            ПРИМЕР ВЫВОДА:
            - Java
            - Spring Boot
            - Spring Security
            - Hibernate
            - PostgreSQL
            - Docker

            ТЕКСТ ВАКАНСИИ:
            """ + text;

        String response = qwenService.askQwen(prompt);
        return parseAndCleanSkills(response);
    }

    private boolean isUrl(String input) {
        return input.trim().matches("^(http|https)://.*$");
    }

    private List<String> parseAndCleanSkills(String response) {
        List<String> result = new ArrayList<>();
        Set<String> seenLower = new HashSet<>();

        for (String rawLine : response.split("\n")) {
            String line = rawLine.trim();
            if (!line.startsWith("-") && !line.startsWith("•") && !line.startsWith("*")) {
                continue;
            }

            line = line.replaceFirst("^[-•*]\\s*", "")
                    .replaceAll("\\*\\*", "")
                    .trim();

            if (line.length() <= 1 || line.length() >= 100) {
                continue;
            }

            // Страховка: если Qwen всё же сгруппировала модули в скобках, например "Spring (Boot 3, Data, Web)"
            int open = line.indexOf('(');
            int close = line.indexOf(')');
            if (open > 0 && close > open && line.substring(open, close).contains(",")) {
                String prefix = line.substring(0, open).trim();
                String[] parts = line.substring(open + 1, close).split(",");
                for (String part : parts) {
                    String expanded = (prefix + " " + part.trim()).trim();
                    addUnique(expanded, seenLower, result);
                }
            } else {
                addUnique(line, seenLower, result);
            }
        }

        return result;
    }

    private void addUnique(String skill, Set<String> seenLower, List<String> result) {
        if (skill.length() <= 1 || skill.length() >= 100) {
            return;
        }
        String key = skill.toLowerCase();
        if (seenLower.add(key)) {
            result.add(skill);
        }
    }
}
