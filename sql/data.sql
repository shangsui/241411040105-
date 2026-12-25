USE smart_lab_scheduler;

-- 密码为 123456 的 BCrypt 哈希；应用首次启动时 PasswordUpgradeRunner 也会自动把历史明文升级为 BCrypt
INSERT INTO users(username, display_name, password, role, major) VALUES
('20240101', '林同学', '$2a$10$S/Tocctn1Wz297tv3TsWo.qOjMSUOoKNtM1gxSROJ15ZQH7.mfWp2', 'STUDENT', '智能科学与技术'),
('teacher01', '王老师', '$2a$10$Y757l2H.P/fR5XjhziTln.TZStRdR/r4zGT870DbHhDe0Bo9P0s3O', 'TEACHER', '计算机科学与技术');

INSERT INTO labs(name, building, floor, capacity, status, focus, equipment_summary, image_url) VALUES
('A-203 机器视觉实验室', '实训楼 A', 2, 24, 'OPEN', '机器视觉', '工业相机、光学平台、GPU 工作站', ''),
('B-108 嵌入式工坊', '实训楼 B', 1, 18, 'OPEN', '硬件开发', '示波器、焊接台、STM32 套件', ''),
('C-401 数据智能工作室', '创新楼 C', 4, 32, 'OPEN', '数据计算', '高性能工作站、白板、静音工位', ''),
('A-305 机器人调试间', '实训楼 A', 3, 12, 'OPEN', '机器人', '机械臂、激光雷达、安全围栏', '');

INSERT INTO bookings(user_id, lab_id, booking_date, start_time, end_time, purpose, status, smart_score, recommendation_reason, approver_id, approved_at, check_in_time) VALUES
(1, 1, CURDATE(), '14:00', '16:00', '目标检测模型采集', 'CONFIRMED', 94, '设备标签与实验目的高度匹配', 2, NOW(), TIMESTAMP(CURDATE(), '14:00')),
(1, 3, DATE_ADD(CURDATE(), INTERVAL 1 DAY), '18:00', '20:00', '课程论文数据清洗', 'CONFIRMED', 88, '安静工位与高性能计算资源匹配', 2, NOW(), NULL),
(2, 2, DATE_ADD(CURDATE(), INTERVAL 2 DAY), '09:00', '11:00', '嵌入式课程答疑', 'CONFIRMED', 91, '硬件工位和示波器资源更适合该任务', 2, NOW(), NULL),
(1, 4, DATE_ADD(CURDATE(), INTERVAL 3 DAY), '14:00', '16:00', '机械臂导航调试与路径规划验证', 'PENDING', 90, '实验目的与机器人方向设备标签匹配', NULL, NULL, NULL);

INSERT INTO notifications(user_id, type, title, content, booking_id, is_read) VALUES
(2, 'APPROVAL_PENDING', '新的预约申请待审批', '林同学申请 A-305 机器人调试间，请及时处理。', 4, 0),
(1, 'APPROVED', '预约已通过', '你申请的 A-203 机器视觉实验室时段已确认。', 1, 1),
(1, 'APPROVED', '预约已通过', '你申请的 C-401 数据智能工作室时段已确认。', 2, 1);
