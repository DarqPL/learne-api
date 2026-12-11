package com.learne.backend.student.learning.repository;

import com.learne.backend.student.learning.entity.PlacementAttempt;
import com.learne.backend.student.learning.entity.PlacementAttemptQuestion;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlacementAttemptQuestionRepository extends JpaRepository<PlacementAttemptQuestion, Long> {
    /**
     * Snapshot options are fetched with the items so attempt reads never trigger lazy loading outside
     * the surrounding read transaction.
     */
    @EntityGraph(attributePaths = "options")
    List<PlacementAttemptQuestion> findByPlacementAttemptOrderBySequenceOrderAsc(PlacementAttempt placementAttempt);
}
