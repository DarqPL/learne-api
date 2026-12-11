package com.learne.backend.student.learning.repository;

import com.learne.backend.teacher.content.enums.CefrLevel;
import com.learne.backend.teacher.content.enums.ContentStatus;
import com.learne.backend.teacher.content.enums.CourseType;
import com.learne.backend.teacher.content.enums.SkillType;

/**
 * Bounded structured coverage projection for course recommendation candidates.
 *
 * <p>One row is produced per approved, non-placement lesson and its questions. Only display-safe
 * metadata is selected: topic name, skill, CEFR level, and knowledge point. Question text, answer
 * keys, options, and student data are never part of this projection.</p>
 */
public interface CourseRecommendationCoverageRow {
    Long getCourseId();
    String getCourseName();
    String getCourseDescription();
    CourseType getCourseType();
    String getCourseLevel();
    String getTeacherName();
    String getTopicName();
    SkillType getLessonSkill();
    SkillType getQuestionSkill();
    CefrLevel getQuestionCefrLevel();
    String getKnowledgePoint();
    ContentStatus getQuestionStatus();
}
