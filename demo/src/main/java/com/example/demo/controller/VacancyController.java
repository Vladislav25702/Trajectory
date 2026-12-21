package com.example.demo.controller;

import com.example.demo.model.Skill;
import com.example.demo.model.Student;
import com.example.demo.model.User;
import com.example.demo.model.Vacancy;
import com.example.demo.model.VacancySkill;
import com.example.demo.repository.SkillRepository;
import com.example.demo.repository.StudentRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.repository.VacancyRepository;
import com.example.demo.repository.VacancySkillRepository;
import com.example.demo.service.QwenService;
import com.example.demo.service.VacancyParserService;
import com.example.demo.service.VacancyService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Controller
@RequestMapping("/api/vacancies")
public class VacancyController {

    @Autowired
    private VacancyService vacancyService;

    @Autowired
    private VacancyParserService vacancyParserService;

    @Autowired
    private VacancyRepository vacancyRepository;

    @Autowired
    private VacancySkillRepository vacancySkillRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private QwenService qwenService;

    /**
     * Получает навыки текущего пользователя.
     * Берем только CLEANED, так как они предназначены для машинного сравнения.
     */
    private List<Skill> getCurrentUserSkills() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByUsername(username).orElseThrow();

        Student student = studentRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new RuntimeException("Студент не найден"));

        return skillRepository.findByStudyPlanIdAndSkillType(student.getStudyPlanId(), "CLEANED");
    }

    /**
     * Анализ вакансий через Apify (старый метод)
     */
    @GetMapping("/analyze")
    @ResponseBody
    public ResponseEntity<?> analyze(@RequestParam String query, @RequestParam(defaultValue = "20") int limit) {
        try {
            List<Skill> mySkills = getCurrentUserSkills();
            if (mySkills.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "У вас нет загруженных навыков. Обратитесь к методисту."));
            }

            List<Map<String, Object>> results = vacancyService.analyzeVacancies(mySkills, query, limit);

            Set<String> allMissing = new HashSet<>();
            for (Map<String, Object> result : results) {
                @SuppressWarnings("unchecked")
                List<String> missing = (List<String>) result.get("missingSkills");
                if (missing != null) {
                    allMissing.addAll(missing);
                }
            }

            Map<String, Object> response = new HashMap<>();
            response.put("vacancies", results);
            response.put("recommendedSkills", allMissing);
            response.put("totalAnalyzed", results.size());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body(Map.of("error", "Ошибка анализа: " + e.getMessage()));
        }
    }

    /**
     * Кастомный анализ по ссылке/тексту с сохранением в историю
     */
    @PostMapping("/analyze-custom")
    @ResponseBody
    public ResponseEntity<?> analyzeCustomVacancy(@RequestBody Map<String, String> body) {
        try {
            String input = body.get("input");
            if (input == null || input.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Введите ссылку на вакансию или её текст"));
            }

            // 1. Извлекаем навыки из вакансии
            List<String> vacancySkills = vacancyParserService.extractSkillsFromInput(input);
            if (vacancySkills.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Не удалось распознать навыки в вакансии."));
            }

            // 2. Получаем чистые навыки текущего студента
            List<Skill> mySkills = getCurrentUserSkills();
            if (mySkills.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "У вас нет навыков. Сначала загрузите учебный план."));
            }

            List<String> studyPlanTexts = mySkills.stream()
                    .map(Skill::getSkillName)
                    .distinct()
                    .toList();

            System.out.println("=== ОТЛАДКА СРАВНЕНИЯ ===");
            System.out.println("Навыки из вакансии (" + vacancySkills.size() + "): " + vacancySkills);
            System.out.println("Навыки из плана (" + studyPlanTexts.size() + "): " + studyPlanTexts);

            // Нормализуем строки учебного плана по словам
            List<Set<String>> planWordSets = studyPlanTexts.stream()
                    .map(this::extractWords)
                    .toList();

            List<String> matched = new ArrayList<>();
            List<String> remainingForQwen = new ArrayList<>();

            // 3. ЖЕЛЕЗНЫЙ ЭТАП: прямое совпадение ключевого слова
            for (String vSkill : vacancySkills) {
                String coreWord = extractCoreWord(vSkill);

                boolean directMatch = coreWord.length() >= 2 && planWordSets.stream()
                        .anyMatch(words -> words.contains(coreWord));

                if (directMatch) {
                    matched.add(vSkill);
                    System.out.println("  [Прямое совпадение] " + vSkill + " (по слову '" + coreWord + "')");
                } else {
                    remainingForQwen.add(vSkill);
                }
            }

            // 4. СЕМАНТИЧЕСКИЙ ЭТАП: отдаём в Qwen ТОЛЬКО то, что не нашлось напрямую
            List<String> missing = new ArrayList<>();
            if (!remainingForQwen.isEmpty()) {
                try {
                    Map<String, List<String>> comparison = qwenService.matchSkills(remainingForQwen, studyPlanTexts);
                    List<String> qwenMatched = comparison.getOrDefault("matched", List.of());
                    List<String> qwenMissing = comparison.getOrDefault("missing", List.of());

                    matched.addAll(qwenMatched);
                    missing.addAll(qwenMissing);

                    System.out.println("  [Qwen] Освоено: " + qwenMatched);
                    System.out.println("  [Qwen] Не хватает: " + qwenMissing);
                } catch (Exception e) {
                    System.out.println("  ⚠️ Ошибка сверки через Qwen (" + e.getMessage() + "). Отправляем остаток в missing.");
                    missing.addAll(remainingForQwen);
                }
            }

            int matchPercent = vacancySkills.isEmpty()
                    ? 0
                    : (int) Math.round((double) matched.size() / vacancySkills.size() * 100);

            // 5. СОХРАНЯЕМ В ИСТОРИЮ
            Vacancy vacancy = new Vacancy();
            vacancy.setUrl(input.startsWith("http") ? input : null);
            vacancy.setRawText(input);
            String title = input.startsWith("http")
                    ? "Вакансия (ссылка)"
                    : "Текст от " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"));
            vacancy.setTitle(title);
            vacancy = vacancyRepository.save(vacancy);

            List<VacancySkill> skillsToSave = new ArrayList<>();
            for (String vSkill : vacancySkills) {
                VacancySkill vs = new VacancySkill();
                vs.setSkillName(vSkill);
                vs.setVacancy(vacancy);
                skillsToSave.add(vs);
            }
            vacancySkillRepository.saveAll(skillsToSave);

            // 6. Формируем ответ
            Map<String, Object> response = new HashMap<>();
            response.put("matchedSkills", matched);
            response.put("missingSkills", missing);
            response.put("matchPercentage", matchPercent);
            response.put("matchPercent", matchPercent);
            response.put("percentage", matchPercent);
            response.put("score", matchPercent);
            response.put("totalSkills", vacancySkills.size());
            response.put("savedVacancyId", vacancy.getId());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body(Map.of("error", "Ошибка анализа вакансии: " + e.getMessage()));
        }
    }

    /**
     * Страница истории вакансий
     */
    @GetMapping("/history")
    public String vacancyHistory(Model model) {
        List<Vacancy> vacancies = vacancyRepository.findAll();
        vacancies.sort((a, b) -> b.getId().compareTo(a.getId()));
        model.addAttribute("vacancies", vacancies);
        return "vacancy-history";
    }

    /**
     * Детали конкретной вакансии из истории
     */
    @GetMapping("/history/{id}")
    public String vacancyDetails(@PathVariable Long id, Model model) {
        Vacancy vacancy = vacancyRepository.findById(id).orElse(null);
        if (vacancy == null) {
            return "redirect:/api/vacancies/history";
        }
        List<VacancySkill> skills = vacancySkillRepository.findByVacancyId(id);
        model.addAttribute("vacancy", vacancy);
        model.addAttribute("skills", skills);
        return "vacancy-details";
    }

    // ============ ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ ============

    /**
     * Выделяет главное слово навыка без версий и скобок.
     * Пример: "Java 17/21" -> "java", "Spring (Boot 3...)" -> "spring"
     */
    private String extractCoreWord(String skill) {
        if (skill == null) return "";
        String cleaned = skill.toLowerCase()
                .replaceAll("\\(.*?\\)", "")
                .replaceAll("[0-9/]+", " ")
                .replaceAll("[^a-zа-яё+#.\\s]", " ")
                .trim();
        if (cleaned.isEmpty()) return "";
        String[] parts = cleaned.split("\\s+");
        // Для составных названий вроде "Apache Kafka" берем значимое слово
        if (parts.length > 1 && (parts[0].equals("apache") || parts[0].equals("ms") || parts[0].equals("microsoft"))) {
            return parts[1];
        }
        return parts[0];
    }

    /**
     * Разбивает предложение учебного плана на множество отдельных слов в нижнем регистре
     */
    private Set<String> extractWords(String text) {
        if (text == null) return Set.of();
        String cleaned = text.toLowerCase()
                .replaceAll("[^a-zа-яё0-9+#.\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        if (cleaned.isEmpty()) return Set.of();
        return new HashSet<>(Arrays.asList(cleaned.split("\\s+")));
    }
}