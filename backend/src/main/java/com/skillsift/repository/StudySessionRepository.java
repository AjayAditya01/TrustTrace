package com.skillsift.repository;

import com.skillsift.model.StudySession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface StudySessionRepository extends JpaRepository<StudySession, Long> {
    List<StudySession> findByUserIdOrderByScheduledDateAscSessionOrderAsc(Long userId);
    List<StudySession> findByStudyPlanIdInOrderByScheduledDateAscSessionOrderAsc(List<Long> planIds);
    List<StudySession> findByUserIdAndStatusAndScheduledDateBefore(Long userId, String status, LocalDate date);
}
