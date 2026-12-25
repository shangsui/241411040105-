package cn.campus.smartlab.controller;

import cn.campus.smartlab.dto.ApiResponse;
import cn.campus.smartlab.dto.RecommendationRequest;
import cn.campus.smartlab.entity.User;
import cn.campus.smartlab.exception.AuthenticationInterceptor;
import cn.campus.smartlab.service.RecommendationService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {
    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @PostMapping
    public ApiResponse<?> recommend(
            @Valid @RequestBody RecommendationRequest request,
            HttpSession session
    ) {
        User user = (User) session.getAttribute(AuthenticationInterceptor.SESSION_USER_KEY);
        request.setUserId(user.getId());
        return ApiResponse.ok(recommendationService.recommend(request, user.getMajor()));
    }
}
