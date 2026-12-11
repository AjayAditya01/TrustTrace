package com.skillsift.repository;

import com.skillsift.model.LearningMilestone;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LearningMilestoneRepository extends JpaRepository<LearningMilestone, Long> {
    List<LearningMilestone> findByStudyPlanIdInOrderByTargetDateAscMilestoneOrderAsc(List<Long> planIds);
}
