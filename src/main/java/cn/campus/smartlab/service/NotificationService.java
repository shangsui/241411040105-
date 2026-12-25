package cn.campus.smartlab.service;

import cn.campus.smartlab.entity.Notification;
import cn.campus.smartlab.mapper.NotificationMapper;
import cn.campus.smartlab.mapper.UserMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class NotificationService {

    private final NotificationMapper notificationMapper;
    private final UserMapper userMapper;

    public NotificationService(NotificationMapper notificationMapper, UserMapper userMapper) {
        this.notificationMapper = notificationMapper;
        this.userMapper = userMapper;
    }

    public void notifyUser(Long userId, String type, String title, String content, Long bookingId) {
        if (userId == null) {
            return;
        }
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(type);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setBookingId(bookingId);
        notification.setIsRead(0);
        notificationMapper.insert(notification);
    }

    public void notifyApprovers(String type, String title, String content, Long bookingId) {
        for (Long approverId : userMapper.findApproverIds()) {
            notifyUser(approverId, type, title, content, bookingId);
        }
    }

    public List<Notification> list(Long userId) {
        return notificationMapper.findByUser(userId);
    }

    public int unreadCount(Long userId) {
        return notificationMapper.countUnread(userId);
    }

    public void markRead(Long id, Long userId) {
        notificationMapper.markRead(id, userId);
    }

    public void markAllRead(Long userId) {
        notificationMapper.markAllRead(userId);
    }
}
