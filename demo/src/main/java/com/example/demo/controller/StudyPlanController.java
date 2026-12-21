package com.example.demo.controller;

import com.example.demo.model.Discipline;
import com.example.demo.model.Skill;
import com.example.demo.model.StudyPlan;
import com.example.demo.repository.DisciplineRepository;
import com.example.demo.repository.SkillRepository;
import com.example.demo.repository.StudyPlanRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Controller
@RequestMapping("/plans")
public class StudyPlanController {

    @Autowired
    private StudyPlanRepository studyPlanRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private DisciplineRepository disciplineRepository;

    /**
     * Страница со списком всех учебных планов.
     */
    @GetMapping
    public String listPlans(Model model) {
        List<StudyPlan> plans = studyPlanRepository.findAll();

        List<Map<String, Object>> planData = new ArrayList<>();
        for (StudyPlan plan : plans) {
            Map<String, Object> item = new HashMap<>();
            item.put("plan", plan);

            List<Skill> skills = skillRepository.findByStudyPlanId(plan.getId());
            item.put("skillsCount", skills.size());

            List<Discipline> disciplines = disciplineRepository.findByStudyPlanId(plan.getId());
            item.put("disciplinesCount", disciplines.size());

            planData.add(item);
        }

        model.addAttribute("plans", planData);
        return "plans";
    }

    /**
     * Детальная страница учебного плана.
     */
    @GetMapping("/{id}")
    public String planDetails(@PathVariable Long id, Model model) {
        StudyPlan plan = studyPlanRepository.findById(id).orElse(null);
        if (plan == null) {
            return "redirect:/plans";
        }

        List<Discipline> disciplines = disciplineRepository.findByStudyPlanId(id);
        List<Skill> skills = skillRepository.findByStudyPlanId(id);

        // группируем навыки по дисциплине
        Map<String, List<Skill>> skillsByDiscipline = new LinkedHashMap<>();
        for (Skill skill : skills) {
            String discipline = skill.getSourceDiscipline() != null
                    ? skill.getSourceDiscipline() : "Без дисциплины";
            skillsByDiscipline.computeIfAbsent(discipline, k -> new ArrayList<>()).add(skill);
        }

        model.addAttribute("plan", plan);
        model.addAttribute("disciplines", disciplines);
        model.addAttribute("skillsByDiscipline", skillsByDiscipline);
        model.addAttribute("totalSkills", skills.size());
        model.addAttribute("totalDisciplines", disciplines.size());

        return "plan-details";
    }

    /**
     * API: удалить план (вместе с его дисциплинами и навыками).
     */
    @DeleteMapping("/{id}")
    @ResponseBody
    public ResponseEntity<?> deletePlan(@PathVariable Long id) {
        try {
            // Удаляем навыки плана
            List<Skill> skills = skillRepository.findByStudyPlanId(id);
            skillRepository.deleteAll(skills);

            // Удаляем дисциплины плана
            List<Discipline> disciplines = disciplineRepository.findByStudyPlanId(id);
            disciplineRepository.deleteAll(disciplines);

            // Удаляем сам план
            studyPlanRepository.deleteById(id);

            return ResponseEntity.ok(Map.of("success", true));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * API: все планы.
     */
    @GetMapping("/api/all")
    @ResponseBody
    public ResponseEntity<List<StudyPlan>> getAllPlansApi() {
        return ResponseEntity.ok(studyPlanRepository.findAll());
    }

    /**
     * API: дисциплины плана.
     */
    @GetMapping("/{id}/disciplines")
    @ResponseBody
    public ResponseEntity<List<Discipline>> getDisciplines(@PathVariable Long id) {
        return ResponseEntity.ok(disciplineRepository.findByStudyPlanId(id));
    }
}