package com.example.demo.service;

import org.springframework.stereotype.Service;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class PDFPlanParser {
    
    
    // Паттерн для дисциплин вида "Б1.О.01 Философия" или "Б1.В.01.01 Технологии..."
    private static final Pattern DISCIPLINE_PATTERN = Pattern.compile(
        "^[+\\-]?\\s*(Б\\d+\\.[ООВВ]?\\.?\\d*\\.?\\d*)\\s+" +
        "([А-ЯЁ][а-яёА-ЯЁ0-9\\s\\-(),./\"]{3,120}?)" +
        "(?=\\s+Б\\d|\\s+\\d|\\s+ФТД|\\s+К\\.М|\\n|$)",
        Pattern.MULTILINE | Pattern.UNICODE_CASE
    );
    
    // Игнорируемые дисциплины
    private static final Set<String> IGNORE = new HashSet<>(Arrays.asList(
        "философия", "история", "физкультура", "физическая культура",
        "иностранный язык", "русский язык", "безопасность жизнедеятельности",
        "основы российской государственности", "правовых знаний"
    ));
    
    public List<DisciplineData> extractDisciplines(String text) {
    System.out.println("🔍 Парсинг дисциплин из PDF...");
    
    // ========== ОТЛАДКА: показываем первые 3000 символов ==========
    System.out.println("=".repeat(80));
    System.out.println("ПЕРВЫЕ 3000 СИМВОЛОВ ПОСЛЕ OCR:");
    System.out.println("=".repeat(80));
    System.out.println(text.substring(0, Math.min(3000, text.length())));
    System.out.println("=".repeat(80));
    
    // ========== ОТЛАДКА: показываем строки с "Б1." ==========
    System.out.println("\nСТРОКИ С Б1.О, Б1.В, ФТД:");
    System.out.println("=".repeat(80));
    int lineNum = 0;
    for (String line : text.split("\n")) {
        lineNum++;
        if (line.contains("Б1.") || line.contains("ФТД") || line.contains("Б2.")) {
            System.out.println("Строка " + lineNum + ": " + line);
        }
    }
    System.out.println("=".repeat(80));
        
        Map<String, DisciplineData> result = new LinkedHashMap<>();
        
        Matcher matcher = DISCIPLINE_PATTERN.matcher(text);
        while (matcher.find()) {
            String code = matcher.group(1).trim();
            String name = cleanName(matcher.group(2));
            
            if (isValid(name)) {
                result.put(code, new DisciplineData(code, name));
            }
        }
        
        System.out.println("✅ Найдено дисциплин: " + result.size());
        for (DisciplineData d : result.values()) {
            System.out.println("   " + d.getCode() + " — " + d.getName());
        }
        
        return new ArrayList<>(result.values());
    }
    
    private String cleanName(String name) {
        name = name.replaceAll("\\s+", " ").trim();
        name = name.replaceAll("\\s*\\d+\\s*$", "").trim();
        name = name.replaceAll("[;:,.]+$", "").trim();
        return name;
    }
    
    private boolean isValid(String name) {
        if (name == null || name.length() < 4 || name.length() > 120) return false;
        String lower = name.toLowerCase();
        
        for (String ignore : IGNORE) {
            if (lower.contains(ignore)) return false;
        }
        
        if (lower.contains("итого") || lower.contains("блок")) return false;
        if (lower.contains("часть") || lower.contains("модуль")) return false;
        if (!name.matches(".*[а-яёА-ЯЁ].*")) return false;
        
        return true;
    }
    
    public static class DisciplineData {
        private String code;
        private String name;
        
        public DisciplineData(String code, String name) {
            this.code = code;
            this.name = name;
        }
        public String getCode() { return code; }
        public String getName() { return name; }
    }
}