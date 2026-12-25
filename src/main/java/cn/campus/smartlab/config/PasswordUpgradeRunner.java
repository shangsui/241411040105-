package cn.campus.smartlab.config;

import cn.campus.smartlab.entity.User;
import cn.campus.smartlab.mapper.UserMapper;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 启动时把历史明文密码平滑升级为 BCrypt 哈希；
 * 已经是 BCrypt 格式（$2 开头）的密码不重复处理，可重复执行。
 */
@Component
public class PasswordUpgradeRunner implements ApplicationRunner {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public PasswordUpgradeRunner(UserMapper userMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<User> users = userMapper.findAll();
        for (User user : users) {
            String stored = user.getPassword();
            if (stored != null && !stored.isBlank() && !stored.startsWith("$2")) {
                userMapper.updatePassword(user.getId(), passwordEncoder.encode(stored));
            }
        }
    }
}
