package cn.campus.smartlab.controller;

import cn.campus.smartlab.dto.ApiResponse;
import cn.campus.smartlab.entity.User;
import cn.campus.smartlab.exception.AuthenticationInterceptor;
import cn.campus.smartlab.exception.ForbiddenException;
import cn.campus.smartlab.service.BookingService;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/approvals")
public class ApprovalController {

    private final BookingService bookingService;

    public ApprovalController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping
    public ApiResponse<?> list(@RequestParam(required = false) String status, HttpSession session) {
        requireApprover(session);
        return ApiResponse.ok(bookingService.approvals(status));
    }

    @GetMapping("/pending-count")
    public ApiResponse<?> pendingCount(HttpSession session) {
        requireApprover(session);
        return ApiResponse.ok(Map.of("count", bookingService.pendingCount()));
    }

    @PostMapping("/{id}/approve")
    public ApiResponse<?> approve(@PathVariable Long id, HttpSession session) {
        User approver = requireApprover(session);
        return ApiResponse.ok("已通过审批", bookingService.approve(id, approver.getId()));
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<?> reject(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body,
            HttpSession session
    ) {
        User approver = requireApprover(session);
        String reason = body == null ? null : body.get("reason");
        return ApiResponse.ok("已驳回申请", bookingService.reject(id, approver.getId(), reason));
    }

    private User requireApprover(HttpSession session) {
        Object current = session.getAttribute(AuthenticationInterceptor.SESSION_USER_KEY);
        if (!(current instanceof User user)) {
            throw new ForbiddenException("请先登录");
        }
        if (!"TEACHER".equals(user.getRole()) && !"ADMIN".equals(user.getRole())) {
            throw new ForbiddenException("仅教师可访问审批中心");
        }
        return user;
    }
}
