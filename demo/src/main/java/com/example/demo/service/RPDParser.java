package com.example.demo.service;

import org.springframework.stereotype.Service;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class RPDParser {

    // Маркер начала дисциплины в сборнике РПД
    private static final Pattern DISC_HEADER = Pattern.compile(
        "РАБОЧАЯ ПРОГРАММА ДИСЦИПЛИНЫ\\s*\\n?\\s*" +
        "(Б\\d+\\.[ООВВ]?\\.?\\d*\\.?\\d*)\\s+([^\\n]+)",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    // Секция "Уметь:"
    private static final Pattern UMEYU_PATTERN = Pattern.compile(
        "Уметь:\\s*(.*?)(?=Владеть:|Знать:|ПК-|ОПК-|УК-|Раздел|Тема|$)",
        Pattern.DOTALL | Pattern.CASE_INSENSITIVE
    );

    // Секция "Владеть:"
    private static final Pattern VLADET_PATTERN = Pattern.compile(
        "Владеть:\\s*(.*?)(?=ПК-|ОПК-|УК-|Раздел|Тема|$)",
        Pattern.DOTALL | Pattern.CASE_INSENSITIVE
    );

    /**
     * Разбить текст сборника РПД на блоки по дисциплинам.
     */
    public List<RPDBlock> splitIntoDisciplines(String rpdText) {
        List<RPDBlock> blocks = new ArrayList<>();

        Matcher m = DISC_HEADER.matcher(rpdText);
        List<int[]> positions = new ArrayList<>();
        List<String[]> headers = new ArrayList<>();

        while (m.find()) {
            positions.add(new int[]{m.start(), m.end()});
            headers.add(new String[]{m.group(1).trim(), m.group(2).trim()});
        }

        System.out.println("📚 Найдено заголовков дисциплин: " + positions.size());

        for (int i = 0; i < positions.size(); i++) {
            int start = positions.get(i)[1];
            int end = (i + 1 < positions.size()) ? positions.get(i + 1)[0] : rpdText.length();
            String blockText = rpdText.substring(start, end);
            blocks.add(new RPDBlock(headers.get(i)[0], headers.get(i)[1], blockText));
        }

        return blocks;
    }

    /**
     * Извлечь навыки из одного блока РПД (без Qwen, регуляркой).
     */
    public List<String> extractSkillsFromBlock(String blockText) {
        List<String> skills = new ArrayList<>();

        Matcher u = UMEYU_PATTERN.matcher(blockText);
        if (u.find()) {
            skills.addAll(parseBulletPoints(u.group(1)));
        }

        Matcher v = VLADET_PATTERN.matcher(blockText);
        if (v.find()) {
            skills.addAll(parseBulletPoints(v.group(1)));
        }

        return new ArrayList<>(new LinkedHashSet<>(skills));
    }

    /**
     * Старый метод — оставлен для совместимости, если где-то вызывается.
     */
    public List<String> extractSkillsFromRPD(String rpdText) {
        System.out.println("📖 Парсинг РПД (старый метод)...");
        List<String> skills = new ArrayList<>();

        Matcher umeyu = UMEYU_PATTERN.matcher(rpdText);
        if (umeyu.find()) {
            skills.addAll(parseBulletPoints(umeyu.group(1)));
        }

        Matcher vladet = VLADET_PATTERN.matcher(rpdText);
        if (vladet.find()) {
            skills.addAll(parseBulletPoints(vladet.group(1)));
        }

        skills = new ArrayList<>(new LinkedHashSet<>(skills));
        System.out.println("✅ Найдено навыков из РПД: " + skills.size());
        return skills;
    }

    private List<String> parseBulletPoints(String text) {
        List<String> result = new ArrayList<>();

        for (String line : text.split("\n")) {
            line = line.trim();
            if (line.startsWith("-")) {
                String skill = line.substring(1).trim();
                if (isValidSkill(skill)) {
                    result.add(skill);
                }
            }
        }

        return result;
    }

    private boolean isValidSkill(String skill) {
        if (skill.length() < 10 || skill.length() > 200) return false;
        if (skill.contains("?????")) return false;
        if (!skill.matches(".*[а-яёА-ЯЁ].*")) return false;
        return true;
    }

    /**
     * Блок одной дисциплины в сборнике РПД.
     */
    public static class RPDBlock {
        private final String code;
        private final String name;
        private final String text;

        public RPDBlock(String code, String name, String text) {
            this.code = code;
            this.name = name;
            this.text = text;
        }

        public String getCode() { return code; }
        public String getName() { return name; }
        public String getText() { return text; }
    }
}