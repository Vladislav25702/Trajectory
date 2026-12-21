package com.example.demo.controller;

import com.example.demo.model.Skill;
import com.example.demo.service.SkillService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Controller
public class SkillController {
    
    @Autowired
    private SkillService skillService;
    
    @GetMapping("/")
    public String index(Model model) {
        model.addAttribute("statistics", skillService.getStatistics());
        return "index";
    }
    
    @GetMapping("/skills")
    public String skills(Model model) {
        model.addAttribute("skillsByDiscipline", skillService.getSkillsGroupedByDiscipline());
        model.addAttribute("totalSkills", skillService.getAllSkills().size());
        model.addAttribute("categoryStats", skillService.getCategoryStats());
        return "skills";
    }
    
    @GetMapping("/search")
    @ResponseBody
    public ResponseEntity<List<Skill>> search(@RequestParam String q) {
        return ResponseEntity.ok(skillService.searchSkills(q));
    }

    @GetMapping("/vacancy")
    public String vacancyPage() {
    return "vacancy"; 
}
}