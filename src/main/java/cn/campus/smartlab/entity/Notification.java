package cn.campus.smartlab.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class Notification {
    private Long id;
    private Long userId;
    private String type;
    private String title;
    private String content;
    private Long bookingId;
    private Integer isRead;
    private LocalDateTime createdAt;
}
