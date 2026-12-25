package cn.campus.smartlab.service;

import cn.campus.smartlab.entity.Lab;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class LabMatchService {
    private static final Map<String, List<String>> SIGNALS = Map.of(
            "机器视觉", List.of("视觉", "图像", "图片", "相机", "目标检测", "目标", "检测", "采集", "识别", "machine", "vision", "camera"),
            "硬件开发", List.of("嵌入式", "硬件", "电路", "焊接", "单片机", "示波器", "开发板", "weld", "circuit", "stm32"),
            "数据计算", List.of("数据", "论文", "课程", "清洗", "训练", "算法", "模型", "分析", "database", "dataset", "paper"),
            "机器人", List.of("机器人", "机械臂", "激光雷达", "导航", "路径规划", "控制", "调试", "robot", "ros")
    );

    public Match evaluate(String purpose, Lab lab) {
        String normalizedPurpose = purpose.toLowerCase(Locale.ROOT);
        String focus = lab.getFocus() == null ? "" : lab.getFocus();
        List<String> signals = SIGNALS.getOrDefault(focus, List.of(focus));

        List<String> hitSignals = new ArrayList<>();
        for (String signal : signals) {
            if (normalizedPurpose.contains(signal.toLowerCase(Locale.ROOT)) && !hitSignals.contains(signal)) {
                hitSignals.add(signal);
            }
        }

        boolean exactFocusMatch = !focus.isBlank() && normalizedPurpose.contains(focus.toLowerCase(Locale.ROOT));
        int score = Math.min(98, 62 + (exactFocusMatch ? 16 : 0) + Math.min(hitSignals.size(), 4) * 7);
        String reason = hitSignals.isEmpty()
                ? "实验目的与该实验室设备标签的直接匹配较少"
                : "实验目的与" + focus + "方向设备标签匹配";
        return new Match(score, reason, hitSignals);
    }

    public record Match(int score, String reason, List<String> signals) {
    }
}
