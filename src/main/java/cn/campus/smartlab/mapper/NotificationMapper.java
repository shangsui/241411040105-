package cn.campus.smartlab.mapper;

import cn.campus.smartlab.entity.Notification;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface NotificationMapper {

    @Insert("""
            insert into notifications(user_id, type, title, content, booking_id, is_read)
            values(#{userId}, #{type}, #{title}, #{content}, #{bookingId}, 0)
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Notification notification);

    @Select("""
            select id, user_id, type, title, content, booking_id, is_read, created_at
            from notifications
            where user_id = #{userId}
            order by created_at desc, id desc
            limit 50
            """)
    List<Notification> findByUser(Long userId);

    @Select("select count(*) from notifications where user_id = #{userId} and is_read = 0")
    int countUnread(Long userId);

    @Update("update notifications set is_read = 1 where id = #{id} and user_id = #{userId} and is_read = 0")
    int markRead(@Param("id") Long id, @Param("userId") Long userId);

    @Update("update notifications set is_read = 1 where user_id = #{userId} and is_read = 0")
    int markAllRead(Long userId);
}
