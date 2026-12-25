package cn.campus.smartlab.controller;

import cn.campus.smartlab.dto.ApiResponse;
import cn.campus.smartlab.entity.User;
import cn.campus.smartlab.exception.AuthenticationInterceptor;
import cn.campus.smartlab.service.NotificationService;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ApiResponse<?> list(HttpSession session) {
        return ApiResponse.ok(notificationService.list(currentUserId(session)));
    }

    @GetMapping("/unread-count")
    public ApiResponse<?> unreadCount(HttpSession session) {
        return ApiResponse.ok(Map.of("count", notificationService.unreadCount(currentUserId(session))));
    }

    @PostMapping("/{id}/read")
    public ApiResponse<?> markRead(@PathVariable Long id, HttpSession session) {
        notificationService.markRead(id, currentUserId(session));
        return ApiResponse.ok("已读", null);
    }

    @PostMapping("/read-all")
    public ApiResponse<?> markAllRead(HttpSession session) {
        notificationService.markAllRead(currentUserId(session));
        return ApiResponse.ok("全部已读", null);
    }

    private Long currentUserId(HttpSession session) {
        User user = (User) session.getAttribute(AuthenticationInterceptor.SESSION_USER_KEY);
        return user.getId();
    }
}
