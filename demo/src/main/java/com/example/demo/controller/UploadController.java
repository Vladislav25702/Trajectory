package com.example.demo.controller;

import com.example.demo.model.Skill;
import com.example.demo.service.PDFSkillExtractorService;
import com.example.demo.service.SkillService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

@Controller
@RequestMapping("/upload")
public class UploadController {
    
    @Autowired
    private PDFSkillExtractorService pdfSkillExtractorService;
    
    @Autowired
    private SkillService skillService;
    
    @GetMapping
    public String uploadPage(Model model) {
        model.addAttribute("totalSkills", skillService.getAllSkills().size());
        return "upload";
    }
    
   @PostMapping("/plan")
@ResponseBody
public ResponseEntity<?> uploadStudyPlan(
        @RequestParam("planFile") MultipartFile planFile,
        @RequestParam(value = "rpdFile", required = false) MultipartFile rpdFile,
        @RequestParam(value = "name", required = false) String name) {
    
    try {
        if (planFile.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Учебный план не загружен"));
        }
        
        String planName = name != null ? name : planFile.getOriginalFilename();
        
        PDFSkillExtractorService.ExtractResult result = 
            pdfSkillExtractorService.extractSkillsFromPDF(planFile, rpdFile, planName);
        
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("studyPlanId", result.getStudyPlanId());
        response.put("totalSkills", result.getTotalSkills());
        response.put("totalDisciplines", result.getTotalDisciplines());
        response.put("message", "Успешно: " + result.getTotalSkills() + " навыков, " +
                                 result.getTotalDisciplines() + " дисциплин");
        
        Map<String, List<String>> byCategory = new HashMap<>();
        for (Skill skill : result.getSkills()) {
            String cat = skill.getSkillCategory() != null ? skill.getSkillCategory() : "Другое";
            byCategory.computeIfAbsent(cat, k -> new ArrayList<>())
                .add(skill.getSkillName());
        }
        response.put("skillsByCategory", byCategory);
        
        return ResponseEntity.ok(response);
        
    } catch (Exception e) {
        e.printStackTrace();
        return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
    }
}
}