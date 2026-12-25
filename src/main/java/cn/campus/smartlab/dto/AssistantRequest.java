package cn.campus.smartlab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AssistantRequest {
    @NotBlank(message = "请输入问题")
    @Size(max = 300, message = "问题长度不能超过 300 个字符")
    private String question;
}
