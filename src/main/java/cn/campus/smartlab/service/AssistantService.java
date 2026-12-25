package cn.campus.smartlab.service;

import cn.campus.smartlab.entity.Booking;
import cn.campus.smartlab.entity.Lab;
import cn.campus.smartlab.mapper.BookingMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 业务规则与个人预约数据问答：
 * 不依赖外部大模型，使用可解释的意图匹配，并直接读取当前用户的真实预约数据。
 */
@Service
public class AssistantService {

    private final BookingMapper bookingMapper;
    private final LabService labService;

    public AssistantService(BookingMapper bookingMapper, LabService labService) {
        this.bookingMapper = bookingMapper;
        this.labService = labService;
    }

    public Answer answer(Long userId, String rawQuestion) {
        String question = rawQuestion == null ? "" : rawQuestion.toLowerCase(Locale.ROOT);

        // 动作类规则优先，避免“取消我的预约”被预约查询截获
        if (containsAny(question, "取消", "撤销", "退订")) {
            return new Answer("打开“我的预约”，对“待审批”或尚未开始的“已确认”记录点击“取消预约/撤销申请”即可；已结束的预约不能取消。", "RULE_CANCEL");
        }
        if (containsAny(question, "冲突", "重叠", "占用", "撞了")) {
            return new Answer("提交和教师审批通过时都会校验实验室时段重叠与个人日程冲突；冲突申请会被记录为“未通过/已驳回”，你可以调整时段或改选推荐实验室后重新提交。", "RULE_CONFLICT");
        }
        // 审批进度查询先于审批规则判断
        if (containsAny(question, "审批进度", "审核进度", "通过了吗", "审批状态", "审核结果", "驳回原因", "待审批的")) {
            return new Answer(approvalProgress(userId), "APPROVAL_PROGRESS");
        }
        if (containsAny(question, "审批", "审核", "教师", "老师通过")) {
            return new Answer("学生提交的预约为“待审批”状态，需要教师在“审批中心”通过或驳回；审批结果会通过右上角“通知”发送，驳回时会注明原因。教师本人提交的预约直接确认。", "RULE_APPROVAL");
        }
        if (containsAny(question, "通知", "消息", "铃铛")) {
            return new Answer("点击右上角“通知”可以查看审批结果、冲突提醒和待办消息，支持单条点击已读和“全部已读”，未读数会每 30 秒自动刷新。", "RULE_NOTIFICATION");
        }
        if (containsAny(question, "几点", "开放时间", "关门", "营业时间", "开放到", "几点开")) {
            return new Answer("实验室每日开放时间为 08:00–22:00，预约的开始和结束时间都必须落在该区间内。", "RULE_HOURS");
        }
        if (containsAny(question, "空闲", "有空", "有没有空", "哪个实验室", "哪些实验室", "开放的实验室", "实验室列表", "场地", "空的实验室", "还有实验室")) {
            return new Answer(availabilityGuide(), "AVAILABILITY");
        }
        if (containsAny(question, "我的预约", "我的安排", "我有哪些", "预约记录", "我的申请", "我的订单", "查预约", "我的日程",
                "哪些预约", "最近预约", "预约了", "预约情况", "我的实验", "有预约", "预约安排")) {
            return new Answer(myBookings(userId, question), "MY_BOOKINGS");
        }
        if (containsAny(question, "推荐", "匹配", "怎么选")) {
            return new Answer("在“预约实验室”中填写实验目的、日期和时段，系统会结合关键词匹配度、你的专业与历史使用偏好、实验室负载和实时可用性排序，并给出推荐理由。", "RULE_RECOMMEND");
        }
        Answer draftAnswer = buildBookingDraft(rawQuestion);
        if (draftAnswer != null) {
            return draftAnswer;
        }
        if (containsAny(question, "你好", "您好", "在吗", "hi", "hello")) {
            return new Answer("你好，我是实验室业务助手。可以问我“我最近有哪些预约”“审批进度怎么样”“哪个实验室空闲”，也可以询问开放时间、取消方法和冲突规则。", "GREETING");
        }
        return new Answer("我可以帮你查询真实预约安排、审批进度和实验室可用情况，也能解答开放时间、取消、冲突、审批与通知规则。试试问“我最近有哪些预约”。", "FALLBACK");
    }

    private String myBookings(Long userId, String question) {
        List<Booking> all = bookingMapper.findByUser(userId);
        LocalDate dateFilter = null;
        if (question.contains("今天")) {
            dateFilter = LocalDate.now();
        } else if (question.contains("明天")) {
            dateFilter = LocalDate.now().plusDays(1);
        }

        LocalDate finalDate = dateFilter;
        LocalDate today = LocalDate.now();
        java.time.LocalTime nowTime = java.time.LocalTime.now();
        List<Booking> upcoming = all.stream()
                .filter(b -> "PENDING".equals(b.getStatus()) || "CONFIRMED".equals(b.getStatus()))
                .filter(this::isNotFinished)
                .filter(b -> finalDate == null || finalDate.equals(b.getBookingDate()))
                .sorted(Comparator.comparing(Booking::getBookingDate).thenComparing(Booking::getStartTime))
                .limit(3)
                .toList();

        if (upcoming.isEmpty()) {
            if (finalDate != null) {
                return (finalDate.equals(LocalDate.now()) ? "今天" : "明天") + "没有待使用的预约。你可以在“预约实验室”中发起新的申请。";
            }
            return "当前没有待使用或待审批的预约。填写实验目的后，系统可以为你推荐合适的实验室和可用时段。";
        }

        StringBuilder builder = new StringBuilder();
        builder.append(dateFilter == null ? "你最近的安排如下：" : "指定日期的预约如下：");
        for (Booking b : upcoming) {
            builder.append('\n')
                    .append(formatDate(b)).append(' ')
                    .append(normalize(b.getStartTime().toString())).append('–')
                    .append(normalize(b.getEndTime().toString())).append(' ')
                    .append(b.getLabName() == null ? "实验室" : b.getLabName())
                    .append("（").append(statusText(b.getStatus())).append("）");
        }
        long pending = all.stream().filter(b -> "PENDING".equals(b.getStatus())).count();
        if (pending > 0) {
            builder.append("\n另有 ").append(pending).append(" 条申请等待教师审批，结果会通过通知发送。");
        }
        return builder.toString();
    }

    private String approvalProgress(Long userId) {
        List<Booking> all = bookingMapper.findByUser(userId);
        long pending = all.stream().filter(b -> "PENDING".equals(b.getStatus())).count();
        Booking lastRejected = all.stream()
                .filter(b -> "REJECTED".equals(b.getStatus()))
                .findFirst()
                .orElse(null);

        StringBuilder builder = new StringBuilder();
        builder.append("当前有 ").append(pending).append(" 条预约正在等待教师审批。");
        if (lastRejected != null) {
            String reason = lastRejected.getRejectReason() != null
                    ? lastRejected.getRejectReason()
                    : lastRejected.getRecommendationReason();
            builder.append("\n最近一条未通过记录：").append(formatDate(lastRejected)).append(' ')
                    .append(lastRejected.getLabName()).append("，原因：")
                    .append(reason == null ? "时段冲突或审批未通过" : reason).append("。");
        }
        if (pending == 0 && lastRejected == null) {
            builder.append("提交新的预约申请后，可在这里查看审批进度。");
        }
        return builder.toString();
    }

    private String availabilityGuide() {
        List<Lab> labs = labService.list();
        if (labs.isEmpty()) {
            return "当前没有开放中的实验室，请联系管理员确认实验室状态。";
        }
        StringBuilder builder = new StringBuilder("当前开放的实验室：");
        int shown = 0;
        for (Lab lab : labs) {
            if (shown++ >= 4) {
                break;
            }
            builder.append('\n').append(lab.getName())
                    .append("（").append(lab.getFocus())
                    .append("，容量 ").append(lab.getCapacity()).append(" 人）");
        }
        builder.append("\n在“预约实验室”填写实验目的、日期和时段后，系统会实时计算各实验室占用情况并按匹配度排序；也可以在“日程视图”查看一周安排。");
        return builder.toString();
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private boolean isNotFinished(Booking booking) {
        LocalDate date = booking.getBookingDate();
        if (date == null) {
            return true;
        }
        LocalDate today = LocalDate.now();
        if (date.isAfter(today)) {
            return true;
        }
        if (date.isBefore(today)) {
            return false;
        }
        return booking.getEndTime() == null || booking.getEndTime().isAfter(java.time.LocalTime.now());
    }

    private String formatDate(Booking booking) {
        LocalDate date = booking.getBookingDate();
        return date.getMonthValue() + "月" + date.getDayOfMonth() + "日";
    }

    private String normalize(String time) {
        return time == null ? "" : time.substring(0, 5);
    }

    private String statusText(String status) {
        return switch (status) {
            case "PENDING" -> "待审批";
            case "CONFIRMED" -> "已确认";
            case "REJECTED" -> "未通过";
            case "CANCELLED" -> "已取消";
            default -> status;
        };
    }

    private static final Map<String, List<String>> FOCUS_WORDS = Map.of(
            "机器视觉", List.of("视觉", "图像", "相机", "检测", "采集", "识别"),
            "硬件开发", List.of("硬件", "嵌入式", "电路", "单片机", "焊接", "示波器"),
            "数据计算", List.of("数据", "论文", "清洗", "模型", "算法", "计算"),
            "机器人", List.of("机器人", "机械臂", "导航", "激光雷达", "路径规划")
    );

    private Answer buildBookingDraft(String rawQuestion) {
        String q = rawQuestion == null ? "" : rawQuestion;
        LocalDate date = parseDate(q);
        LocalTime[] range = parseTimeRange(q);
        Lab lab = parseLab(q);
        String purpose = parsePurpose(q);

        boolean actionRequest = containsAny(q,
                "帮我约", "我要预约", "我想预约", "预约一个", "预约一间", "预约实验室",
                "订一个", "订一间", "预订", "帮我订", "帮我申请", "申请一个实验室", "约一间");
        boolean slotSignal = range != null && (lab != null || !purpose.isBlank());
        boolean dateLabSignal = date != null && lab != null;
        if (!actionRequest && !slotSignal && !dateLabSignal) {
            return null;
        }

        List<String> missing = new ArrayList<>();
        if (date == null) {
            missing.add("日期（如明天、12月28日）");
        }
        if (range == null) {
            missing.add("时段（如下午2点到4点）");
        }
        if (lab == null) {
            missing.add("实验室（如 A-203 或机器视觉实验室）");
        }

        Map<String, Object> draft = new HashMap<>();
        if (date != null) {
            draft.put("bookingDate", date.toString());
        }
        if (range != null) {
            draft.put("startTime", hourMinute(range[0]));
            draft.put("endTime", hourMinute(range[1]));
        }
        if (lab != null) {
            draft.put("labId", lab.getId());
            draft.put("labName", lab.getName());
        }
        draft.put("purpose", purpose);
        draft.put("missing", missing);

        if (missing.isEmpty()) {
            String text = "已按你的描述整理好预约草稿：" + date + " "
                    + hourMinute(range[0]) + "–" + hourMinute(range[1]) + " "
                    + lab.getName()
                    + (purpose.isBlank() ? "，实验目的可在预约页补充" : "，用途：" + purpose)
                    + "。点击下方按钮前往确认，提交后需等待教师审批。";
            return new Answer(text, "BOOKING_DRAFT", draft);
        }

        StringBuilder text = new StringBuilder("可以，我能帮你把信息填到预约页，但还缺少：")
                .append(String.join("、", missing))
                .append("。可以这样说：“明天下午2点到4点在 A-203 做目标检测采集”。");
        List<String> recognized = new ArrayList<>();
        if (date != null) {
            recognized.add("日期 " + date);
        }
        if (range != null) {
            recognized.add("时段 " + hourMinute(range[0]) + "–" + hourMinute(range[1]));
        }
        if (lab != null) {
            recognized.add(lab.getName());
        }
        if (!recognized.isEmpty()) {
            text.append("\n已识别：").append(String.join("，", recognized)).append("。");
        }
        return new Answer(text.toString(), "BOOKING_CLARIFY", draft);
    }

    private LocalDate parseDate(String q) {
        LocalDate today = LocalDate.now();
        if (q.contains("今天") || q.contains("今晚")) {
            return today;
        }
        if (q.contains("明天") || q.contains("明晚")) {
            return today.plusDays(1);
        }
        if (q.contains("后天")) {
            return today.plusDays(2);
        }

        Matcher iso = Pattern.compile("(20\\d{2})-(\\d{1,2})-(\\d{1,2})").matcher(q);
        if (iso.find()) {
            try {
                return LocalDate.of(Integer.parseInt(iso.group(1)),
                        Integer.parseInt(iso.group(2)), Integer.parseInt(iso.group(3)));
            } catch (Exception ignored) {
                return null;
            }
        }

        Matcher md = Pattern.compile("(\\d{1,2})月(\\d{1,2})[日号]").matcher(q);
        if (md.find()) {
            try {
                int month = Integer.parseInt(md.group(1));
                int day = Integer.parseInt(md.group(2));
                LocalDate date = LocalDate.of(today.getYear(), month, day);
                if (date.isBefore(today)) {
                    date = date.plusYears(1);
                }
                return date;
            } catch (Exception ignored) {
                return null;
            }
        }

        Matcher week = Pattern.compile("(?:下周|本周|这周)?\\s*(?:周|星期)([一二三四五六日天])").matcher(q);
        if (week.find()) {
            int target = switch (week.group(1)) {
                case "一" -> 1;
                case "二" -> 2;
                case "三" -> 3;
                case "四" -> 4;
                case "五" -> 5;
                case "六" -> 6;
                default -> 7;
            };
            int delta = (target - today.getDayOfWeek().getValue() + 7) % 7;
            if (q.contains("下周")) {
                delta += 7;
            }
            return today.plusDays(delta);
        }
        return null;
    }

    private LocalTime[] parseTimeRange(String q) {
        int afternoonShift = (q.contains("下午") || q.contains("晚上")
                || q.contains("晚间") || q.contains("今晚")) ? 12 : 0;

        Matcher range = Pattern.compile(
                "(\\d{1,2})(?:[:：](\\d{1,2}))?\\s*点?\\s*[-–—~到至]\\s*"
                        + "(\\d{1,2})(?:[:：](\\d{1,2}))?\\s*点?").matcher(q);
        if (range.find()) {
            Integer sh = parseHour(range.group(1), afternoonShift);
            int sm = range.group(2) != null ? Integer.parseInt(range.group(2)) : 0;
            Integer eh = parseHour(range.group(3), afternoonShift);
            int em = range.group(4) != null ? Integer.parseInt(range.group(4)) : 0;
            LocalTime start = buildTime(sh, sm);
            LocalTime end = buildTime(eh, em);
            if (start != null && end != null && end.isAfter(start) && !end.isAfter(LocalTime.of(22, 0))) {
                return new LocalTime[]{start, end};
            }
            return null;
        }

        Matcher single = Pattern.compile("(\\d{1,2})[:：点](\\d{1,2})?").matcher(q);
        if (single.find()) {
            Integer sh = parseHour(single.group(1), afternoonShift);
            int sm = single.group(2) != null ? Integer.parseInt(single.group(2)) : 0;
            LocalTime start = buildTime(sh, sm);
            if (start != null) {
                LocalTime end = start.plusHours(2);
                if (!end.isAfter(LocalTime.of(22, 0))) {
                    return new LocalTime[]{start, end};
                }
            }
            return null;
        }

        if (q.contains("上午") || q.contains("早上")) {
            return new LocalTime[]{LocalTime.of(10, 0), LocalTime.of(12, 0)};
        }
        if (q.contains("下午")) {
            return new LocalTime[]{LocalTime.of(14, 0), LocalTime.of(16, 0)};
        }
        if (q.contains("晚上") || q.contains("晚间") || q.contains("今晚")) {
            return new LocalTime[]{LocalTime.of(19, 0), LocalTime.of(21, 0)};
        }
        return null;
    }

    private Integer parseHour(String text, int shift) {
        if (text == null) {
            return null;
        }
        int hour = Integer.parseInt(text);
        if (shift > 0 && hour < 12) {
            hour += shift;
        }
        return hour;
    }

    private LocalTime buildTime(Integer hour, int minute) {
        if (hour == null || hour < 0 || hour > 23 || minute < 0 || minute > 59) {
            return null;
        }
        try {
            return LocalTime.of(hour, minute);
        } catch (Exception e) {
            return null;
        }
    }

    private Lab parseLab(String q) {
        String normalized = q.replace("-", "").replace(" ", "").toUpperCase(Locale.ROOT);
        Lab best = null;
        int bestScore = 0;
        for (Lab lab : labService.list()) {
            int score = 0;
            String name = lab.getName() == null ? "" : lab.getName();

            Matcher code = Pattern.compile("([A-Za-z])-?(\\d{3})").matcher(name);
            if (code.find()) {
                String codeNorm = (code.group(1) + code.group(2)).toUpperCase(Locale.ROOT);
                if (normalized.contains(codeNorm)) {
                    score += 10;
                }
            }
            if (!name.isBlank() && q.contains(name)) {
                score += 5;
            }
            List<String> words = FOCUS_WORDS.get(lab.getFocus());
            if (words != null) {
                for (String word : words) {
                    if (q.contains(word)) {
                        score += 2;
                        break;
                    }
                }
            }
            if (score > bestScore) {
                bestScore = score;
                best = lab;
            }
        }
        return bestScore > 0 ? best : null;
    }

    private String parsePurpose(String q) {
        Matcher matcher = Pattern.compile(
                "(?:用来|用于|为了|做|训练|分析|采集|调试|清洗|开发|实现|验证|测试|跑)"
                        + "([\\u4e00-\\u9fa5A-Za-z0-9，,、]{2,40})").matcher(q);
        if (!matcher.find()) {
            return "";
        }
        String purpose = matcher.group(1);
        purpose = purpose.split(
                "(今天|今晚|明天|明晚|后天|上午|早上|下午|晚上|晚间|"
                        + "\\d{1,2}\\s*点|\\d{1,2}[:：]|\\d{1,2}\\s*月|\\d{1,2}[-/])")[0];
        purpose = purpose.replaceAll("[，,。、\\s]+$", "").trim();
        if (purpose.length() < 2) {
            return "";
        }
        return purpose.length() > 255 ? purpose.substring(0, 255) : purpose;
    }

    private String hourMinute(LocalTime time) {
        return time == null ? "" : time.toString().substring(0, 5);
    }

    public record Answer(String answer, String intent, Map<String, Object> draft) {
        public Answer(String answer, String intent) {
            this(answer, intent, null);
        }
    }
}
