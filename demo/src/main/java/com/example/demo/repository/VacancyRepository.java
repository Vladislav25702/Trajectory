package com.example.demo.repository;

import com.example.demo.model.Vacancy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;


@Repository
public interface VacancyRepository extends JpaRepository<Vacancy, Long> {
    List<Vacancy> findByTitleContainingIgnoreCaseOrUrlContainingIgnoreCase(String title, String url);
}

