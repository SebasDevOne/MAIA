package com.maia.agent.infrastructure.adapter.in.web;

import com.maia.agent.application.port.in.ListPendingReviewsUseCase;
import com.maia.agent.application.port.in.ListPendingReviewsUseCase.PendingReview;
import com.maia.shared.web.PageParams;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** HU-11: bandeja de revision. Solo ADMIN. */
@RestController
@RequestMapping("/api/agent/decisions/pending")
@PreAuthorize("hasRole('ADMIN')")
class PendingReviewsController {

    private final ListPendingReviewsUseCase reviews;

    PendingReviewsController(ListPendingReviewsUseCase reviews) {
        this.reviews = reviews;
    }

    @GetMapping
    ResponseEntity<List<PendingReview>> pending(@RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return reviews.findPending(new PageParams(page, size)).toResponse();
    }
}
