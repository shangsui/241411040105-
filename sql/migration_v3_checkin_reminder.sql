-- 增量迁移：签到 / 爽约 / 开始前提醒（适用于已存在的 smart_lab_scheduler 库，可重复执行）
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

CALL smartlab_add_column('bookings', 'check_in_time', 'check_in_time DATETIME NULL AFTER reject_reason');
CALL smartlab_add_column('bookings', 'remind_sent', 'remind_sent TINYINT(1) NOT NULL DEFAULT 0 AFTER check_in_time');

DROP PROCEDURE IF EXISTS smartlab_add_column;

-- 爽约扫描索引（已存在时忽略）
SET @idx_exists := (
    SELECT COUNT(1) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'bookings' AND INDEX_NAME = 'idx_booking_noshow'
);
SET @idx_sql := IF(@idx_exists = 0,
    'ALTER TABLE bookings ADD INDEX idx_booking_noshow (status, booking_date, end_time)',
    'SELECT 1');
PREPARE idx_stmt FROM @idx_sql;
EXECUTE idx_stmt;
DEALLOCATE PREPARE idx_stmt;

-- 历史已结束的确认预约视为已正常使用，补签到时间，避免上线后被一次性标记为爽约
UPDATE bookings
SET check_in_time = TIMESTAMP(booking_date, start_time)
WHERE status = 'CONFIRMED'
  AND check_in_time IS NULL
  AND (
        booking_date < CURDATE()
        OR (booking_date = CURDATE() AND end_time <= CURTIME())
      );
