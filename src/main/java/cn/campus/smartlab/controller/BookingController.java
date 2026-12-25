package cn.campus.smartlab.controller;

import cn.campus.smartlab.dto.ApiResponse;
import cn.campus.smartlab.dto.BookingRequest;
import cn.campus.smartlab.entity.Booking;
import cn.campus.smartlab.entity.User;
import cn.campus.smartlab.exception.AuthenticationInterceptor;
import cn.campus.smartlab.service.BookingService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {
    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping
    public ApiResponse<?> list(HttpSession session) {
        return ApiResponse.ok(bookingService.byUser(currentUserId(session)));
    }

    @GetMapping("/page")
    public ApiResponse<?> page(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String scope,
            @RequestParam(required = false) String keyword,
            HttpSession session
    ) {
        return ApiResponse.ok(bookingService.page(
                currentUserId(session), page, size, status, scope, keyword));
    }

    @PostMapping("/{id}/check-in")
    public ApiResponse<?> checkIn(@PathVariable Long id, HttpSession session) {
        Booking booking = bookingService.checkIn(id, currentUserId(session));
        return ApiResponse.ok("签到成功", booking);
    }

    @GetMapping("/calendar")
    public ApiResponse<?> calendar(
            @RequestParam(required = false) LocalDate date,
            @RequestParam(required = false) LocalDate start,
            @RequestParam(required = false) LocalDate end
    ) {
        if (start != null && end != null) {
            return ApiResponse.ok(bookingService.byDateRange(start, end));
        }
        return ApiResponse.ok(bookingService.byDate(date == null ? LocalDate.now() : date));
    }

    @PostMapping
    public ApiResponse<?> create(@Valid @RequestBody BookingRequest request, HttpSession session) {
        User user = (User) session.getAttribute(AuthenticationInterceptor.SESSION_USER_KEY);
        request.setUserId(user.getId());
        Booking booking = bookingService.create(request, user.getRole());
        String message = "PENDING".equals(booking.getStatus())
                ? "申请已提交，等待教师审批"
                : "预约成功";
        return ApiResponse.ok(message, booking);
    }

    @DeleteMapping("/{id}")
    public ApiResponse<?> cancel(@PathVariable Long id, HttpSession session) {
        bookingService.cancel(id, currentUserId(session));
        return ApiResponse.ok("已取消", null);
    }

    private Long currentUserId(HttpSession session) {
        User user = (User) session.getAttribute(AuthenticationInterceptor.SESSION_USER_KEY);
        return user.getId();
    }
}
