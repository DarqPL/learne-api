package com.learne.backend.student.learning.dto;

import java.util.List;

public record PlacementQuestionResponse(Long id, String type, String questionText, String knowledgePoint,
        String skill, String cefrLevel, int sequenceOrder, String listeningAudioUrl,
        String listeningAudioPublicId, List<StudentQuizOptionResponse> options) {}
