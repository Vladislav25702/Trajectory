package com.example.demo.service;

import com.example.demo.model.Discipline;
import com.example.demo.model.Skill;
import com.example.demo.model.StudyPlan;
import com.example.demo.repository.DisciplineRepository;
import com.example.demo.repository.SkillRepository;
import com.example.demo.repository.StudyPlanRepository;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class PDFSkillExtractorService {

    @Autowired
    private OCRService ocrService;

    @Autowired
    private RPDParser rpdParser;

    @Autowired
    private QwenService qwenService;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private StudyPlanRepository studyPlanRepository;

    @Autowired
    private DisciplineRepository disciplineRepository;

    @Transactional
    public ExtractResult extractSkillsFromPDF(
            MultipartFile planFile,
            MultipartFile rpdFile,
            String planName) throws Exception {

        System.out.println("====================================================");
        System.out.println("planFile = " + (planFile != null ? planFile.getOriginalFilename() : "null"));
        System.out.println("rpdFile  = " + (rpdFile != null ? rpdFile.getOriginalFilename() : "null"));
        System.out.println("====================================================");

        // ============ 1. Читаем оба файла ============
        String planText = (planFile != null && !planFile.isEmpty())
                ? extractText(planFile)
                : "";
        String rpdText = (rpdFile != null && !rpdFile.isEmpty())
                ? extractText(rpdFile)
                : "";

        System.out.println("📄 planText: " + planText.length() + " символов");
        System.out.println("📄 rpdText:  " + rpdText.length() + " символов");

        // ============ 2. Извлекаем шапку: приоритет — РПД ============
        String programCode = extractProgramCode(rpdText);
        if ("Не указан".equals(programCode) || programCode == null) {
            System.out.println("⚠️ Код направления не найден в РПД, смотрю в плане...");
            programCode = extractProgramCode(planText);
        }

        String specialization = extractSpecialization(rpdText);
        if ("Не указана".equals(specialization)) {
            System.out.println("⚠️ Профиль не найден в РПД, смотрю в плане...");
            specialization = extractSpecialization(planText);
        }

        Integer year = extractYear(rpdText);
        if (year == null) year = extractYear(planText);

        // ============ 3. Сохраняем StudyPlan ============
        StudyPlan plan = new StudyPlan();
        plan.setFilename(planName);
        plan.setProgramCode(programCode);
        plan.setSpecialization(specialization);
        plan.setStartYear(year);
        StudyPlan savedPlan = studyPlanRepository.save(plan);

        System.out.println("✅ StudyPlan id=" + savedPlan.getId()
                + ", code=" + programCode
                + ", spec=" + specialization
                + ", year=" + year);

        // ============ 4. Если РПД нет — план создан без дисциплин ============
        if (rpdText.isEmpty()) {
            System.out.println("⚠️ РПД не передан — план без дисциплин");
            return new ExtractResult(savedPlan.getId(), 0, 0, Collections.emptyList());
        }

        // ============ 5. Разбиваем РПД на дисциплины ============
        List<RPDParser.RPDBlock> blocks = rpdParser.splitIntoDisciplines(rpdText);
        System.out.println("📚 Найдено дисциплин: " + blocks.size());

        if (blocks.isEmpty()) {
            return new ExtractResult(savedPlan.getId(), 0, 0, Collections.emptyList());
        }

        // ============ 6. Обрабатываем дисциплины ============
        List<Discipline> savedDisciplines = new ArrayList<>();
        List<Skill> allSkills = new ArrayList<>();

        for (RPDParser.RPDBlock block : blocks) {
            // Сохраняем дисциплину
            Discipline disc = new Discipline();
            disc.setStudyPlanId(savedPlan.getId());
            disc.setDisciplineCode(block.getCode());
            disc.setDisciplineName(block.getName());
            savedDisciplines.add(disciplineRepository.save(disc));

            // 1. Извлекаем оригинальные навыки (регулярка → Qwen)
            List<String> rawSkills = rpdParser.extractSkillsFromBlock(block.getText());
            if (rawSkills.isEmpty()) {
                System.out.println("  ⚠️ Qwen fallback для " + block.getName());
                try {
                    rawSkills = qwenService.extractSkillsFromRPDBlock(block.getText());
                } catch (Exception e) {
                    System.err.println("  Qwen error: " + e.getMessage());
                }
            }

            // 2. Сохраняем ОРИГИНАЛЬНЫЕ навыки (как есть)
            for (String originalSkill : rawSkills) {
                Skill skill = new Skill();
                skill.setSkillName(originalSkill);
                skill.setSourceDiscipline(block.getName());
                skill.setStudyPlanId(savedPlan.getId());
                skill.setSkillCategory(determineCategory(originalSkill));
                skill.setConfidenceScore(1.0);
                skill.setSkillType("ORIGINAL"); // Помечаем как оригинал
                allSkills.add(skill);
            }

            // 3. Прогоняем через Qwen для получения ЧИСТЫХ навыков
            List<String> cleanedSkills = new ArrayList<>();
            for (String rawSkill : rawSkills) {
                try {
                    String prompt = """
                        Извлеки из этого текста ТОЛЬКО конкретные профессиональные навыки, 
                        компетенции или технологии (Hard Skills). 
                        Это могут быть инструменты, методы, программное обеспечение, 
                        методики, стандарты или технологии из любой области.
                        
                        ПРАВИЛА:
                        1. Верни список, каждый навык с новой строки, начиная с "- ".
                        2. Игнорируй общие слова (например, "умение работать", "знание", "способность").
                        3. Игнорируй soft skills (коммуникабельность, ответственность).
                        4. Только конкретные названия (например, "Java", "1С:Бухгалтерия", "ГОСТ 34.602", "MS Excel").
                        5. Если конкретных навыков нет, верни пустую строку.
                        
                        ТЕКСТ: %s
                        """.formatted(rawSkill);
                    
                    String qwenResponse = qwenService.askQwen(prompt);
                    List<String> parsed = parseAndCleanSkills(qwenResponse);
                    cleanedSkills.addAll(parsed);
                } catch (Exception e) {
                    System.err.println("  Ошибка очистки Qwen: " + e.getMessage());
                }
            }

            // 4. Сохраняем ОЧИЩЕННЫЕ навыки
            for (String cleanSkill : cleanedSkills) {
                Skill skill = new Skill();
                skill.setSkillName(cleanSkill);
                skill.setSourceDiscipline(block.getName());
                skill.setStudyPlanId(savedPlan.getId());
                skill.setSkillCategory(determineCategory(cleanSkill));
                skill.setConfidenceScore(0.9);
                skill.setSkillType("CLEANED"); // Помечаем как очищенный
                allSkills.add(skill);
            }

            System.out.println("  ✓ " + block.getCode() + " " + block.getName()
                    + " — " + rawSkills.size() + " оригинальных, " + cleanedSkills.size() + " очищенных");
        }

        // ============ 7. Сохраняем навыки и обновляем счётчики ============
        List<Skill> savedSkills = skillRepository.saveAll(allSkills);
        savedPlan.setTotalDisciplines(savedDisciplines.size());
        savedPlan.setTotalSkills(savedSkills.size());
        studyPlanRepository.save(savedPlan);

        System.out.println("✅ Итого: " + savedDisciplines.size()
                + " дисциплин, " + savedSkills.size() + " навыков (включая оригинальные)");

        return new ExtractResult(savedPlan.getId(), savedSkills.size(),
                savedDisciplines.size(), savedSkills);
    }

    // ============ Вспомогательные методы ============

    private String extractText(MultipartFile file) throws Exception {
        StringBuilder allText = new StringBuilder();
        try (PDDocument document = PDDocument.load(file.getInputStream())) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            stripper.setLineSeparator("\n");
            stripper.setWordSeparator(" ");

            for (int i = 1; i <= document.getNumberOfPages(); i++) {
                stripper.setStartPage(i);
                stripper.setEndPage(i);
                allText.append(stripper.getText(document)).append("\n");
            }
        }
        return allText.toString();
    }

    private String extractProgramCode(String text) {
        Matcher m = Pattern.compile("(\\d+\\.\\d+\\.\\d+)").matcher(text);
        return m.find() ? m.group(1) : "Не указан";
    }

    private String extractSpecialization(String text) {
        Matcher m = Pattern.compile("Специализация:\\s*([^\\n]+)").matcher(text);
        if (m.find()) return m.group(1).trim();

        m = Pattern.compile("Направленность \\(профиль\\)\\s*\\n?\\s*([^\\n]+)").matcher(text);
        return m.find() ? m.group(1).trim() : "Не указана";
    }

    private Integer extractYear(String text) {
        Matcher m = Pattern.compile("год начала подготовки[^\\d]*(\\d{4})",
                Pattern.CASE_INSENSITIVE).matcher(text);
        if (m.find()) return Integer.parseInt(m.group(1));

        m = Pattern.compile("(20\\d{2})\\s*год").matcher(text);
        return m.find() ? Integer.parseInt(m.group(1)) : null;
    }

    private String determineCategory(String skillName) {
        String lower = skillName.toLowerCase();
        if (lower.contains("python") || lower.contains("java") || lower.contains("sql")
                || lower.contains("программир")) return "Программирование";
        if (lower.contains("машинн") || lower.contains("нейронн")) return "Машинное обучение";
        if (lower.contains("данн") || lower.contains("анализ")) return "Анализ данных";
        if (lower.contains("docker") || lower.contains("linux")) return "DevOps";
        if (lower.contains("коммуникац") || lower.contains("команд")) return "Soft Skills";
        return "Другое";
    }

    private List<String> parseAndCleanSkills(String response) {
        return response.lines()
                .map(String::trim)
                .filter(line -> line.startsWith("-") || line.startsWith("•") || line.startsWith("*"))
                .map(line -> line.replaceFirst("^[-•*]\\s*", ""))
                .map(line -> line.replaceAll("\\*\\*", ""))
                .map(String::trim)
                .filter(line -> line.length() > 1 && line.length() < 150)
                .distinct()
                .toList();
    }

    public static class ExtractResult {
        private Long studyPlanId;
        private int totalSkills;
        private int totalDisciplines;
        private List<Skill> skills;

        public ExtractResult(Long id, int skills, int disc, List<Skill> list) {
            this.studyPlanId = id;
            this.totalSkills = skills;
            this.totalDisciplines = disc;
            this.skills = list;
        }
        public Long getStudyPlanId() { return studyPlanId; }
        public int getTotalSkills() { return totalSkills; }
        public int getTotalDisciplines() { return totalDisciplines; }
        public List<Skill> getSkills() { return skills; }
    }
}