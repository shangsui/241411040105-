package cn.campus.smartlab.dto;
import jakarta.validation.constraints.NotBlank; import lombok.Data;
import java.time.LocalDate; import java.time.LocalTime;
@Data public class RecommendationRequest { private Long userId; @NotBlank private String purpose; private LocalDate bookingDate; private LocalTime preferredStart; private LocalTime preferredEnd; }
