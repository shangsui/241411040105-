package cn.campus.smartlab.controller;

import cn.campus.smartlab.dto.ApiResponse;
import cn.campus.smartlab.dto.AssistantRequest;
import cn.campus.smartlab.entity.User;
import cn.campus.smartlab.exception.AuthenticationInterceptor;
import cn.campus.smartlab.service.AssistantService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @PostMapping("/query")
    public ApiResponse<?> query(
            @Valid @RequestBody AssistantRequest request,
            HttpSession session
    ) {
        User user = (User) session.getAttribute(AuthenticationInterceptor.SESSION_USER_KEY);
        Long userId = user == null ? null : user.getId();
        AssistantService.Answer answer = assistantService.answer(userId, request.getQuestion());
        Map<String, Object> data = new HashMap<>();
        data.put("answer", answer.answer());
        data.put("intent", answer.intent());
        data.put("source", "smart-business-assistant");
        if (answer.draft() != null) {
            data.put("draft", answer.draft());
        }
        return ApiResponse.ok(data);
    }
}
