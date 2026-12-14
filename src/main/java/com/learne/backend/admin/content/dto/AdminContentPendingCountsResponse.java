package com.learne.backend.admin.content.dto;

public record AdminContentPendingCountsResponse(
        long courses,
        long covers,
        long visibilityRequests
) {
}
