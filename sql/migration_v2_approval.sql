-- 增量迁移：审批流 + 站内通知（适用于已存在的 smart_lab_scheduler 库，可重复执行）
USE smart_lab_scheduler;

DROP PROCEDURE IF EXISTS smartlab_add_column;
DELIMITER //
CREATE PROCEDURE smartlab_add_column(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_ddl VARCHAR(500)
)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = p_table
          AND COLUMN_NAME = p_column
    ) THEN
        SET @sql = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN ', p_ddl);
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //
DELIMITER ;

CALL smartlab_add_column('bookings', 'approver_id', 'approver_id BIGINT NULL AFTER recommendation_reason');
CALL smartlab_add_column('bookings', 'approved_at', 'approved_at TIMESTAMP NULL AFTER approver_id');
CALL smartlab_add_column('bookings', 'reject_reason', 'reject_reason VARCHAR(255) NULL AFTER approved_at');

DROP PROCEDURE IF EXISTS smartlab_add_column;

-- 审批人外键（若不存在）
SET @fk_exists := (
    SELECT COUNT(1) FROM information_schema.TABLE_CONSTRAINTS
    WHERE CONSTRAINT_SCHEMA = DATABASE()
      AND TABLE_NAME = 'bookings'
      AND CONSTRAINT_NAME = 'fk_booking_approver'
);
SET @fk_sql := IF(@fk_exists = 0,
    'ALTER TABLE bookings ADD CONSTRAINT fk_booking_approver FOREIGN KEY (approver_id) REFERENCES users(id)',
    'SELECT 1');
PREPARE fk_stmt FROM @fk_sql;
EXECUTE fk_stmt;
DEALLOCATE PREPARE fk_stmt;

CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    type VARCHAR(30) NOT NULL,
    title VARCHAR(100) NOT NULL,
    content VARCHAR(255),
    booking_id BIGINT NULL,
    is_read TINYINT(1) NOT NULL DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES users(id),
    INDEX idx_notification_user (user_id, is_read, created_at)
) ENGINE=InnoDB;

-- 补充审批相关索引（已存在时忽略报错）
SET @idx_exists := (
    SELECT COUNT(1) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'bookings' AND INDEX_NAME = 'idx_booking_status_date'
);
SET @idx_sql := IF(@idx_exists = 0,
    'ALTER TABLE bookings ADD INDEX idx_booking_status_date (status, booking_date)',
    'SELECT 1');
PREPARE idx_stmt FROM @idx_sql;
EXECUTE idx_stmt;
DEALLOCATE PREPARE idx_stmt;

-- 若没有待审批演示数据，则补一条并通知教师
INSERT INTO bookings(user_id, lab_id, booking_date, start_time, end_time, purpose, status, smart_score, recommendation_reason)
SELECT 1, 4, DATE_ADD(CURDATE(), INTERVAL 3 DAY), '14:00', '16:00',
       '机械臂导航调试与路径规划验证', 'PENDING', 90, '实验目的与机器人方向设备标签匹配'
WHERE NOT EXISTS (
    SELECT 1 FROM bookings WHERE status = 'PENDING' AND purpose = '机械臂导航调试与路径规划验证'
);

INSERT INTO notifications(user_id, type, title, content, booking_id, is_read)
SELECT 2, 'APPROVAL_PENDING', '新的预约申请待审批',
       CONCAT('林同学申请 ', l.name, '，请及时处理。'), b.id, 0
FROM bookings b
JOIN labs l ON l.id = b.lab_id
WHERE b.status = 'PENDING'
  AND b.purpose = '机械臂导航调试与路径规划验证'
  AND NOT EXISTS (
      SELECT 1 FROM notifications n
      WHERE n.booking_id = b.id AND n.type = 'APPROVAL_PENDING'
  );
