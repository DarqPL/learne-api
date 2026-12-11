package com.learne.backend.teacher.content.importexport.model;

import java.util.List;

public record QuestionImportModel(Long questionId, int orderIndex, String type, String questionText,
        String explanation, String correctAnswer, String knowledgePoint, String difficulty, Integer xpReward,
        List<OptionImportModel> options, String cefrLevel) {
    public QuestionImportModel(Long questionId, int orderIndex, String type, String questionText,
            String explanation, String correctAnswer, String knowledgePoint, String difficulty, Integer xpReward,
            List<OptionImportModel> options) {
        this(questionId, orderIndex, type, questionText, explanation, correctAnswer, knowledgePoint, difficulty,
                xpReward, options, null);
    }

    public QuestionImportModel {
        options = List.copyOf(options);
    }
}
