package cn.campus.smartlab.service;

import cn.campus.smartlab.dto.RecommendationRequest;
import cn.campus.smartlab.entity.Booking;
import cn.campus.smartlab.entity.Lab;
import cn.campus.smartlab.mapper.BookingMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class RecommendationService {

    private final LabService labService;
    private final BookingMapper bookingMapper;
    private final LabMatchService labMatchService;

    public RecommendationService(
            LabService labService,
            BookingMapper bookingMapper,
            LabMatchService labMatchService
    ) {
        this.labService = labService;
        this.bookingMapper = bookingMapper;
        this.labMatchService = labMatchService;
    }

    public List<Map<String, Object>> recommend(RecommendationRequest request, String major) {
        LocalDate date = request.getBookingDate() == null
                ? LocalDate.now().plusDays(1)
                : request.getBookingDate();
        LocalTime start = request.getPreferredStart() == null
                ? LocalTime.of(18, 0)
                : request.getPreferredStart();
        LocalTime end = request.getPreferredEnd() == null
                ? start.plusHours(2)
                : request.getPreferredEnd();

        if (date.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("预约日期不能早于今天");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("结束时间必须晚于开始时间");
        }
        if (start.isBefore(LocalTime.of(8, 0)) || end.isAfter(LocalTime.of(22, 0))) {
            throw new IllegalArgumentException("实验室开放时间为 08:00–22:00");
        }

        List<Lab> labs = labService.list();
        Map<Long, Lab> labMap = labs.stream()
                .collect(Collectors.toMap(Lab::getId, lab -> lab));

        // 历史偏好：统计该学生有效预约中各实验方向的使用次数
        Map<String, Long> focusUsage = bookingMapper.findByUser(request.getUserId()).stream()
                .filter(b -> "CONFIRMED".equals(b.getStatus()) || "PENDING".equals(b.getStatus()))
                .map(Booking::getLabId)
                .map(labMap::get)
                .filter(Objects::nonNull)
                .map(Lab::getFocus)
                .filter(Objects::nonNull)
                .collect(Collectors.groupingBy(focus -> focus, Collectors.counting()));

        // 近期负载：未来 7 天各实验室已确认预约量，作为负载均衡弱信号
        LocalDate today = LocalDate.now();
        Map<Long, Long> weeklyLoad = bookingMapper.findByDateRange(today, today.plusDays(6)).stream()
                .collect(Collectors.groupingBy(Booking::getLabId, Collectors.counting()));

        List<Map<String, Object>> recommendations = new ArrayList<>();
        for (Lab lab : labs) {
            LabMatchService.Match match = labMatchService.evaluate(request.getPurpose(), lab);
            String focus = lab.getFocus() == null ? "" : lab.getFocus();

            int score = match.score();
            List<String> personalReasons = new ArrayList<>();

            int majorBonus = majorBonus(major, focus);
            if (majorBonus > 0) {
                score += majorBonus;
                personalReasons.add("与你的专业方向相关");
            }

            long usedCount = focusUsage.getOrDefault(focus, 0L);
            int historyBonus = (int) Math.min(8, usedCount * 2);
            if (historyBonus > 0) {
                score += historyBonus;
                personalReasons.add("结合你过往常用该方向实验室");
            }

            long load = weeklyLoad.getOrDefault(lab.getId(), 0L);
            if (load == 0) {
                score += 2;
                personalReasons.add("近七天预约较少、时段更宽松");
            }
            score = Math.min(98, score);

            boolean labAvailable = bookingMapper.countOverlap(lab.getId(), date, start, end) == 0;
            boolean userAvailable = bookingMapper.countUserOverlap(request.getUserId(), date, start, end) == 0;
            boolean available = labAvailable && userAvailable;

            String reason = match.reason();
            if (!match.signals().isEmpty()) {
                String words = match.signals().stream().limit(4).collect(Collectors.joining("、"));
                reason += "（命中：" + words + "）";
            }
            if (!personalReasons.isEmpty()) {
                reason += "；" + String.join("，", personalReasons);
            }

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("lab", lab);
            item.put("score", score);
            item.put("reason", reason);
            item.put("matchedSignals", match.signals());
            item.put("personalReasons", personalReasons);
            item.put("date", date);
            item.put("start", start);
            item.put("end", end);
            item.put("available", available);
            item.put(
                    "availabilityLabel",
                    !userAvailable ? "与个人预约冲突" : (labAvailable ? "时段可用" : "时段已占用")
            );
            recommendations.add(item);
        }

        recommendations.sort(
                Comparator.<Map<String, Object>, Boolean>comparing(item -> (Boolean) item.get("available"))
                        .reversed()
                        .thenComparing(item -> (Integer) item.get("score"), Comparator.reverseOrder())
        );
        return recommendations;
    }

    private int majorBonus(String major, String focus) {
        if (major == null || major.isBlank()) {
            return 0;
        }
        boolean data = containsAny(major, "数据", "大数据", "人工智能", "智能科学", "软件", "计算机", "算法", "网络");
        boolean hardware = containsAny(major, "电子", "物联网", "嵌入式", "自动化", "通信", "硬件");
        boolean robot = containsAny(major, "自动化", "机器人", "机械", "人工智能", "智能科学", "控制");
        boolean vision = containsAny(major, "人工智能", "智能科学", "数据", "计算机", "软件", "光电", "图像");

        return switch (focus) {
            case "数据计算" -> data ? 5 : 0;
            case "机器视觉" -> vision ? 4 : 0;
            case "硬件开发" -> hardware ? 4 : 0;
            case "机器人" -> robot ? 4 : 0;
            default -> 0;
        };
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
