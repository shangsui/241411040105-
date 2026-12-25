package cn.campus.smartlab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class RecommendationRequest {
    private Long userId;

    @NotBlank(message = "请填写实验目的")
    @Size(max = 255, message = "实验目的不能超过 255 个字符")
    private String purpose;

    private LocalDate bookingDate;
    private LocalTime preferredStart;
    private LocalTime preferredEnd;
}
