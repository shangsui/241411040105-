package cn.campus.smartlab.controller;

import cn.campus.smartlab.dto.ApiResponse;
import cn.campus.smartlab.dto.LoginRequest;
import cn.campus.smartlab.entity.User;
import cn.campus.smartlab.exception.AuthenticationInterceptor;
import cn.campus.smartlab.mapper.UserMapper;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public AuthController(UserMapper userMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<?>> login(@Valid @RequestBody LoginRequest request, HttpSession session) {
        User user = userMapper.findByUsername(request.getUsername());
        if (user == null || !matchesAndUpgrade(user, request.getPassword())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.fail("账号或密码错误"));
        }

        user.setPassword(null);
        session.setAttribute(AuthenticationInterceptor.SESSION_USER_KEY, user);
        return ResponseEntity.ok(ApiResponse.ok(Map.of("user", user)));
    }

    /**
     * 兼容历史明文：库内为 BCrypt 时用编码器校验；否则按明文比对，
     * 比对通过后立即升级为哈希。
     */
    private boolean matchesAndUpgrade(User user, String rawPassword) {
        String stored = user.getPassword();
        if (stored == null || rawPassword == null) {
            return false;
        }
        if (stored.startsWith("$2")) {
            return passwordEncoder.matches(rawPassword, stored);
        }
        if (stored.equals(rawPassword)) {
            userMapper.updatePassword(user.getId(), passwordEncoder.encode(rawPassword));
            return true;
        }
        return false;
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<?>> currentUser(HttpSession session) {
        Object currentUser = session.getAttribute(AuthenticationInterceptor.SESSION_USER_KEY);
        if (!(currentUser instanceof User user)) {
            return ResponseEntity.ok(ApiResponse.ok(Map.of("authenticated", false)));
        }
        return ResponseEntity.ok(ApiResponse.ok(Map.of("authenticated", true, "user", user)));
    }

    @PostMapping("/logout")
    public ApiResponse<?> logout(HttpSession session) {
        session.invalidate();
        return ApiResponse.ok("已安全退出", null);
    }
}
