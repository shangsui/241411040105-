package cn.campus.smartlab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class LoginRequest {
    @NotBlank(message = "请输入账号")
    @Size(max = 50, message = "账号长度不能超过 50 个字符")
    private String username;

    @NotBlank(message = "请输入密码")
    @Size(max = 100, message = "密码长度不能超过 100 个字符")
    private String password;
}
