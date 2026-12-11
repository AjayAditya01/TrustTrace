package com.skillsift.repository;

import com.skillsift.model.LearningPreferences;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface LearningPreferencesRepository extends JpaRepository<LearningPreferences, Long> {
    Optional<LearningPreferences> findByUserId(Long userId);
}
