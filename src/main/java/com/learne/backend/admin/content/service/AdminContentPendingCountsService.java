package com.learne.backend.admin.content.service;

import com.learne.backend.admin.content.dto.AdminContentPendingCountsResponse;
import com.learne.backend.teacher.content.enums.CourseRevisionStatus;
import com.learne.backend.teacher.content.enums.CourseVisibilityRequestStatus;
import com.learne.backend.teacher.content.repository.CourseRevisionRepository;
import com.learne.backend.teacher.content.repository.CourseVisibilityRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminContentPendingCountsService {
    private final CourseRevisionRepository revisions;
    private final AdminCourseCoverReviewService covers;
    private final CourseVisibilityRequestRepository visibilityRequests;

    public AdminContentPendingCountsService(
            CourseRevisionRepository revisions,
            AdminCourseCoverReviewService covers,
            CourseVisibilityRequestRepository visibilityRequests) {
        this.revisions = revisions;
        this.covers = covers;
        this.visibilityRequests = visibilityRequests;
    }

    @Transactional(readOnly = true)
    public AdminContentPendingCountsResponse pendingCounts() {
        return new AdminContentPendingCountsResponse(
                revisions.countLatestByStatus(CourseRevisionStatus.PENDING_REVIEW),
                covers.countPending(),
                visibilityRequests.countByStatus(CourseVisibilityRequestStatus.PENDING));
    }
}
