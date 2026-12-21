package com.example.demo.service;

import com.example.demo.model.Skill;
import com.example.demo.repository.SkillRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.regex.Pattern;
import java.util.regex.Matcher;

@Service
public class ImportService {
    
    @Autowired
    private SkillRepository skillRepository;
    
    @Transactional
    public int importSkillsFromFile(String filePath) {
        int count = 0;
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            String currentDiscipline = null;
            Pattern disciplinePattern = Pattern.compile("📚\\s*(.+)$");
            Pattern skillPattern = Pattern.compile("^•\\s*(.+)$");
            
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("=") || line.startsWith("ИТОГОВЫЙ")) continue;
                
                Matcher discMatcher = disciplinePattern.matcher(line);
                if (discMatcher.find()) {
                    currentDiscipline = discMatcher.group(1).trim();
                    continue;
                }
                
                Matcher skillMatcher = skillPattern.matcher(line);
                if (skillMatcher.find() && currentDiscipline != null) {
                    String skillName = skillMatcher.group(1).trim();
                    Skill skill = new Skill();
                    skill.setSkillName(skillName);
                    skill.setSourceDiscipline(currentDiscipline);
                    skill.setStudyPlanId(1L);
                    skill.setConfidenceScore(0.9);
                    skillRepository.save(skill);
                    count++;
                }
            }
        } catch (IOException e) {
            System.err.println("Ошибка импорта: " + e.getMessage());
        }
        return count;
    }
}