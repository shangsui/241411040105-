package cn.campus.smartlab.mapper;
import cn.campus.smartlab.entity.Booking; import org.apache.ibatis.annotations.*; import java.time.*; import java.util.*;
@Mapper public interface BookingMapper {
 @Select("select b.id,b.user_id,b.lab_id,l.name lab_name,u.display_name user_name,b.booking_date,b.start_time,b.end_time,b.purpose,b.status,b.smart_score,b.recommendation_reason,b.created_at from bookings b join labs l on l.id=b.lab_id join users u on u.id=b.user_id where b.user_id=#{userId} order by b.booking_date desc,b.start_time desc") List<Booking> findByUser(Long userId);
 @Select("select b.id,b.user_id,b.lab_id,l.name lab_name,u.display_name user_name,b.booking_date,b.start_time,b.end_time,b.purpose,b.status,b.smart_score,b.recommendation_reason,b.created_at from bookings b join labs l on l.id=b.lab_id join users u on u.id=b.user_id where b.booking_date=#{date} and b.status='CONFIRMED' order by b.start_time") List<Booking> findByDate(LocalDate date);
 @Select("select count(*) from bookings where lab_id=#{labId} and booking_date=#{date} and status='CONFIRMED' and start_time < #{endTime} and end_time > #{startTime}") int countOverlap(Long labId,LocalDate date,LocalTime startTime,LocalTime endTime);
 @Select("select count(*) from bookings where user_id=#{userId} and booking_date=#{date} and status='CONFIRMED' and start_time < #{endTime} and end_time > #{startTime}") int countUserOverlap(Long userId,LocalDate date,LocalTime startTime,LocalTime endTime);
 @Insert("insert into bookings(user_id,lab_id,booking_date,start_time,end_time,purpose,status,smart_score,recommendation_reason) values(#{userId},#{labId},#{bookingDate},#{startTime},#{endTime},#{purpose},'CONFIRMED',#{smartScore},#{recommendationReason})") @Options(useGeneratedKeys=true,keyProperty="id") int insert(Booking booking);
 @Update("update bookings set status='CANCELLED' where id=#{id} and user_id=#{userId} and status='CONFIRMED'") int cancel(@Param("id")Long id,@Param("userId")Long userId);
 @Select("select count(*) from bookings where booking_date>=curdate() and status='CONFIRMED'") int countUpcoming();
 @Select("select count(*) from bookings where booking_date=curdate() and status='CONFIRMED'") int countToday();
 @Select("select count(*) from bookings where status='CONFIRMED' and booking_date>=curdate() and booking_date<date_add(curdate(),interval 7 day)") int countWeek();
 @Select("select count(*) from bookings where booking_date>=curdate() and status='CONFIRMED' and smart_score<70") int countNeedAttention();
 @Select("select booking_date date,count(*) total from bookings where booking_date>=curdate() and booking_date<date_add(curdate(),interval 7 day) and status='CONFIRMED' group by booking_date order by booking_date") List<Map<String,Object>> dailyStats();
}
