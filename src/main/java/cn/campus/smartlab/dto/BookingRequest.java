package cn.campus.smartlab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class BookingRequest {
    private Long userId;

    @NotNull(message = "请选择实验室")
    private Long labId;

    @NotNull(message = "请选择预约日期")
    private LocalDate bookingDate;

    @NotNull(message = "请选择开始时间")
    private LocalTime startTime;

    @NotNull(message = "请选择结束时间")
    private LocalTime endTime;

    @NotBlank(message = "请填写实验目的")
    @Size(max = 255, message = "实验目的不能超过 255 个字符")
    private String purpose;
}
