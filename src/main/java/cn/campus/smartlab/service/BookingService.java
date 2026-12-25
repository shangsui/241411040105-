package cn.campus.smartlab.service;

import cn.campus.smartlab.dto.BookingRequest;
import cn.campus.smartlab.entity.Booking;
import cn.campus.smartlab.entity.Lab;
import cn.campus.smartlab.exception.BookingConflictException;
import cn.campus.smartlab.exception.ForbiddenException;
import cn.campus.smartlab.mapper.BookingMapper;
import cn.campus.smartlab.mapper.LabMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class BookingService {

    private static final Set<String> APPROVAL_STATUSES =
            Set.of("PENDING", "CONFIRMED", "REJECTED", "CANCELLED", "NO_SHOW");

    private final BookingMapper bookingMapper;
    private final LabMapper labMapper;
    private final LabMatchService labMatchService;
    private final NotificationService notificationService;

    @Value("${app.booking.no-show-limit:3}")
    private int noShowLimit;

    @Value("${app.booking.check-in-early-minutes:15}")
    private int checkInEarlyMinutes;

    public BookingService(
            BookingMapper bookingMapper,
            LabMapper labMapper,
            LabMatchService labMatchService,
            NotificationService notificationService
    ) {
        this.bookingMapper = bookingMapper;
        this.labMapper = labMapper;
        this.labMatchService = labMatchService;
        this.notificationService = notificationService;
    }

    public List<Booking> byUser(Long userId) {
        return bookingMapper.findByUser(userId);
    }

    public List<Booking> byDate(LocalDate date) {
        return bookingMapper.findByDate(date);
    }

    public List<Booking> byDateRange(LocalDate start, LocalDate end) {
        if (start == null || end == null || end.isBefore(start)) {
            throw new IllegalArgumentException("日程区间不合法");
        }
        return bookingMapper.findByDateRange(start, end);
    }

    public Booking create(BookingRequest request, String role) {
        if ("STUDENT".equals(role)
                && bookingMapper.countNoShow(request.getUserId()) >= noShowLimit) {
            throw new IllegalArgumentException(
                    "你已有 " + noShowLimit + " 次爽约记录，预约权限已被限制，请联系教师处理");
        }

        Lab lab = labMapper.findById(request.getLabId());
        if (lab == null || !"OPEN".equals(lab.getStatus())) {
            throw new IllegalArgumentException("该实验室当前不可预约");
        }
        if (request.getBookingDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("预约日期不能早于今天");
        }
        if (!request.getEndTime().isAfter(request.getStartTime())) {
            throw new IllegalArgumentException("结束时间必须晚于开始时间");
        }
        if (request.getStartTime().isBefore(LocalTime.of(8, 0))
                || request.getEndTime().isAfter(LocalTime.of(22, 0))) {
            throw new IllegalArgumentException("实验室开放时间为 08:00–22:00");
        }

        if (bookingMapper.countOverlap(
                request.getLabId(),
                request.getBookingDate(),
                request.getStartTime(),
                request.getEndTime()
        ) > 0) {
            recordConflict(request, "实验室时段已被其他预约占用");
            notifyRejected(request.getUserId(), null, "实验室时段已被其他预约占用");
            throw new BookingConflictException("该实验室时段已被预约，已保留冲突记录");
        }

        if (bookingMapper.countUserOverlap(
                request.getUserId(),
                request.getBookingDate(),
                request.getStartTime(),
                request.getEndTime()
        ) > 0) {
            recordConflict(request, "与该用户的其他预约时段冲突");
            notifyRejected(request.getUserId(), null, "与你的其他预约时段冲突");
            throw new BookingConflictException("你的预约时段存在冲突，已保留冲突记录");
        }

        LabMatchService.Match match = labMatchService.evaluate(request.getPurpose(), lab);
        boolean autoConfirmed = "TEACHER".equals(role) || "ADMIN".equals(role);

        Booking booking = new Booking();
        booking.setUserId(request.getUserId());
        booking.setLabId(request.getLabId());
        booking.setBookingDate(request.getBookingDate());
        booking.setStartTime(request.getStartTime());
        booking.setEndTime(request.getEndTime());
        booking.setPurpose(request.getPurpose().trim());
        booking.setStatus(autoConfirmed ? "CONFIRMED" : "PENDING");
        booking.setSmartScore(match.score());
        booking.setRecommendationReason(match.reason());
        bookingMapper.insert(booking);

        if (!autoConfirmed) {
            String content = lab.getName() + " " + request.getBookingDate() + " "
                    + request.getStartTime() + "–" + request.getEndTime() + " 有新的预约申请待审批。";
            notificationService.notifyApprovers(
                    "APPROVAL_PENDING", "新的预约申请待审批", content, booking.getId());
        }
        return booking;
    }

    private void recordConflict(BookingRequest request, String reason) {
        bookingMapper.insertRejected(
                request.getUserId(),
                request.getLabId(),
                request.getBookingDate(),
                request.getStartTime(),
                request.getEndTime(),
                request.getPurpose().trim(),
                reason
        );
    }

    private void notifyRejected(Long userId, Long bookingId, String reason) {
        notificationService.notifyUser(
                userId,
                "BOOKING_REJECTED",
                "预约未通过",
                "提交的预约存在冲突：" + reason,
                bookingId
        );
    }

    public void cancel(Long id, Long userId) {
        if (bookingMapper.cancel(id, userId) == 0) {
            throw new IllegalArgumentException("预约不存在、已取消或已结束");
        }
    }

    public Booking checkIn(Long id, Long userId) {
        Booking booking = bookingMapper.findById(id);
        if (booking == null) {
            throw new IllegalArgumentException("预约不存在");
        }
        if (!userId.equals(booking.getUserId())) {
            throw new ForbiddenException("只能为自己的预约签到");
        }
        if (!"CONFIRMED".equals(booking.getStatus())) {
            throw new IllegalArgumentException("当前状态不可签到");
        }
        if (booking.getCheckInTime() != null) {
            throw new IllegalArgumentException("你已签到，请勿重复签到");
        }

        LocalDateTime start = booking.getBookingDate().atTime(booking.getStartTime());
        LocalDateTime end = booking.getBookingDate().atTime(booking.getEndTime());
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(start.minusMinutes(checkInEarlyMinutes))) {
            throw new IllegalArgumentException("开始前 " + checkInEarlyMinutes + " 分钟内才可签到");
        }
        if (now.isAfter(end)) {
            throw new IllegalArgumentException("预约已结束，无法签到");
        }

        if (bookingMapper.checkIn(id, userId) == 0) {
            throw new IllegalArgumentException("签到失败，预约状态可能已变更");
        }
        return bookingMapper.findById(id);
    }

    public Map<String, Object> page(Long userId, int page, int size,
                                    String status, String scope, String keyword) {
        if (page < 1) {
            page = 1;
        }
        if (size < 1 || size > 50) {
            size = 5;
        }
        String normalizedStatus = normalizeStatusFilter(status);
        String normalizedScope = scope == null ? "all" : scope.trim().toLowerCase();
        if (!Set.of("all", "upcoming", "completed").contains(normalizedScope)) {
            normalizedScope = "all";
        }
        String normalizedKeyword = keyword == null ? null : keyword.trim();
        if (normalizedKeyword != null && normalizedKeyword.isBlank()) {
            normalizedKeyword = null;
        }

        long total = bookingMapper.countPage(
                userId, normalizedStatus, normalizedScope, normalizedKeyword);
        int pages = total == 0 ? 0 : (int) ((total + size - 1) / size);
        if (page > pages && pages > 0) {
            page = pages;
        }
        int offset = (page - 1) * size;
        List<Booking> records = total == 0
                ? List.of()
                : bookingMapper.findPage(userId, normalizedStatus, normalizedScope,
                        normalizedKeyword, offset, size);

        Map<String, Object> result = new HashMap<>();
        result.put("records", records);
        result.put("total", total);
        result.put("page", page);
        result.put("size", size);
        result.put("pages", pages);
        return result;
    }

    private String normalizeStatusFilter(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status)) {
            return null;
        }
        String normalized = status.trim().toUpperCase();
        return APPROVAL_STATUSES.contains(normalized) ? normalized : null;
    }

    /**
     * 每 10 分钟执行：
     * 1) 当天已结束但未签到的确认预约标记为爽约并通知；
     * 2) 给 60 分钟内开始的确认预约发送一次提醒（remind_sent 幂等）。
     */
    @Scheduled(cron = "0 */10 * * * ?")
    @Transactional
    public void scheduledMaintenance() {
        for (Booking booking : bookingMapper.findEndedUncheckedToday()) {
            if (bookingMapper.markNoShow(booking.getId()) > 0) {
                notificationService.notifyUser(
                        booking.getUserId(),
                        "NO_SHOW",
                        "预约被标记为爽约",
                        "你预约的 " + booking.getLabName() + "（" + formatSlot(booking)
                                + "）结束前未签到，已记为爽约；累计 " + noShowLimit + " 次将限制预约。",
                        booking.getId()
                );
            }
        }

        for (Booking booking : bookingMapper.findDueReminders()) {
            if (bookingMapper.markReminded(booking.getId()) > 0) {
                notificationService.notifyUser(
                        booking.getUserId(),
                        "BOOKING_REMINDER",
                        "预约即将开始",
                        "你预约的 " + booking.getLabName() + " 将于 "
                                + hourMinute(booking.getStartTime()) + " 开始，请提前到达并在“我的预约”中签到。",
                        booking.getId()
                );
            }
        }
    }

    private String hourMinute(LocalTime time) {
        return time == null ? "" : time.toString().substring(0, 5);
    }

    public List<Booking> approvals(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status)) {
            return bookingMapper.findAll();
        }
        String normalized = status.trim().toUpperCase();
        if (!APPROVAL_STATUSES.contains(normalized)) {
            throw new IllegalArgumentException("审批状态筛选不合法");
        }
        return bookingMapper.findByStatus(normalized);
    }

    public int pendingCount() {
        return bookingMapper.countPendingAll();
    }

    @Transactional
    public Booking approve(Long id, Long approverId) {
        Booking booking = bookingMapper.findById(id);
        if (booking == null) {
            throw new IllegalArgumentException("预约申请不存在");
        }
        if (!"PENDING".equals(booking.getStatus())) {
            throw new IllegalArgumentException("该申请已处理，请勿重复审批");
        }

        if (bookingMapper.countOverlap(
                booking.getLabId(),
                booking.getBookingDate(),
                booking.getStartTime(),
                booking.getEndTime()
        ) > 0) {
            throw new BookingConflictException("该实验室时段已存在确认预约冲突，无法通过，请驳回或协调时间");
        }
        if (bookingMapper.countUserOverlap(
                booking.getUserId(),
                booking.getBookingDate(),
                booking.getStartTime(),
                booking.getEndTime()
        ) > 0) {
            throw new BookingConflictException("该学生在同一时段已有确认预约，无法通过");
        }

        int rows = bookingMapper.approve(id, approverId);
        if (rows == 0) {
            throw new IllegalArgumentException("审批失败，申请状态可能已被其他教师变更");
        }

        notificationService.notifyUser(
                booking.getUserId(),
                "APPROVED",
                "预约申请已通过",
                "你申请的 " + booking.getLabName() + "（" + formatSlot(booking) + "）已通过审批。",
                id
        );
        return bookingMapper.findById(id);
    }

    @Transactional
    public Booking reject(Long id, Long approverId, String reason) {
        Booking booking = bookingMapper.findById(id);
        if (booking == null) {
            throw new IllegalArgumentException("预约申请不存在");
        }
        if (!"PENDING".equals(booking.getStatus())) {
            throw new IllegalArgumentException("该申请已处理，请勿重复审批");
        }

        String rejectReason = (reason == null || reason.isBlank()) ? "未通过审批" : reason.trim();
        if (rejectReason.length() > 255) {
            rejectReason = rejectReason.substring(0, 255);
        }

        int rows = bookingMapper.reject(id, approverId, rejectReason);
        if (rows == 0) {
            throw new IllegalArgumentException("驳回失败，申请状态可能已被其他教师变更");
        }

        notificationService.notifyUser(
                booking.getUserId(),
                "REJECTED",
                "预约申请被驳回",
                "你申请的 " + booking.getLabName() + "（" + formatSlot(booking)
                        + "）未通过审批。原因：" + rejectReason,
                id
        );
        return bookingMapper.findById(id);
    }

    private String formatSlot(Booking booking) {
        return booking.getBookingDate() + " " + booking.getStartTime() + "–" + booking.getEndTime();
    }

    public Map<String, Object> dashboard() {
        Map<String, Object> dashboard = new HashMap<>();
        dashboard.put("upcoming", bookingMapper.countUpcoming());
        dashboard.put("today", bookingMapper.countToday());
        dashboard.put("week", bookingMapper.countWeek());
        dashboard.put("needAttention", bookingMapper.countNeedAttention());
        dashboard.put("rejectedTotal", bookingMapper.countRejectedTotal());
        dashboard.put("rejectedToday", bookingMapper.countRejectedToday());
        dashboard.put("pendingCount", bookingMapper.countPendingAll());
        dashboard.put("dailyStats", bookingMapper.dailyStats());
        return dashboard;
    }
}
