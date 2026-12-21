package com.example.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class StudySkillsApplication {
    public static void main(String[] args) {
        SpringApplication.run(StudySkillsApplication.class, args);
        System.out.println("http://localhost:8080");
    }
}