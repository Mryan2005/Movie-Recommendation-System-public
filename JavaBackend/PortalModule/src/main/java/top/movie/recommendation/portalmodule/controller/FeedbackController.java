package top.movie.recommendation.portalmodule.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import top.movie.recommendation.portalmodule.dto.ApiResponse;
import top.movie.recommendation.portalmodule.dto.ContentFeedbackRequest;
import top.movie.recommendation.portalmodule.mapper.ContentFeedbackMapper;
import top.movie.recommendation.portalmodule.model.ContentFeedback;
import top.movie.recommendation.portalmodule.model.User;
import top.movie.recommendation.portalmodule.service.UserSessionService;

@RestController
@RequestMapping("/api/feedback")
@RequiredArgsConstructor
public class FeedbackController {

    private final ContentFeedbackMapper contentFeedbackMapper;
    private final UserSessionService userSessionService;

    @PostMapping
    public ApiResponse<ContentFeedback> submitFeedback(
            @Valid @RequestBody ContentFeedbackRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        User user = userSessionService.resolveActiveUser(authorization);
        ContentFeedback feedback = new ContentFeedback();
        feedback.setUserId(user.getId());
        feedback.setTargetType(request.targetType());
        feedback.setTargetId(request.targetId());
        feedback.setTargetName(request.targetName());
        feedback.setContent(request.content());
        contentFeedbackMapper.insert(feedback);
        return ApiResponse.ok("纠错反馈已提交", feedback);
    }
}
