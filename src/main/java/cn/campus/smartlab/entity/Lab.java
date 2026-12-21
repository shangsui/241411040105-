package cn.campus.smartlab.entity;
import lombok.Data;
import java.time.LocalDateTime;
@Data public class Lab {
    private Long id; private String name; private String building; private Integer floor; private Integer capacity;
    private String status; private String focus; private String equipmentSummary; private String imageUrl; private LocalDateTime createdAt;
}
