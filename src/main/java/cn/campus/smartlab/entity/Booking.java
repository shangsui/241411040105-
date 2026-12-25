package cn.campus.smartlab.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
public class Booking {
    private Long id;
    private Long userId;
    private Long labId;
    private String labName;
    private String userName;
    private LocalDate bookingDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String purpose;
    private String status;
    private Integer smartScore;
    private String recommendationReason;
    private Long approverId;
    private LocalDateTime approvedAt;
    private String rejectReason;
    private LocalDateTime checkInTime;
    private Integer remindSent;
    private LocalDateTime createdAt;
}
