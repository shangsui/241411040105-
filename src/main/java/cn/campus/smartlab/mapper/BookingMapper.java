package cn.campus.smartlab.mapper;

import cn.campus.smartlab.entity.Booking;
import org.apache.ibatis.annotations.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface BookingMapper {

    String COLUMNS = """
            b.id, b.user_id, b.lab_id, l.name lab_name, u.display_name user_name,
            b.booking_date, b.start_time, b.end_time, b.purpose, b.status,
            b.smart_score, b.recommendation_reason, b.approver_id, b.approved_at,
            b.reject_reason, b.check_in_time, b.created_at
            """;

    @Select("select " + COLUMNS + """
            from bookings b
            join labs l on l.id = b.lab_id
            join users u on u.id = b.user_id
            where b.user_id = #{userId}
            order by b.booking_date desc, b.start_time desc
            """)
    List<Booking> findByUser(Long userId);

    @Select("select " + COLUMNS + """
            from bookings b
            join labs l on l.id = b.lab_id
            join users u on u.id = b.user_id
            where b.id = #{id}
            """)
    Booking findById(Long id);

    @Select("select " + COLUMNS + """
            from bookings b
            join labs l on l.id = b.lab_id
            join users u on u.id = b.user_id
            where b.booking_date = #{date} and b.status = 'CONFIRMED'
            order by b.start_time
            """)
    List<Booking> findByDate(LocalDate date);

    @Select("select " + COLUMNS + """
            from bookings b
            join labs l on l.id = b.lab_id
            join users u on u.id = b.user_id
            where b.booking_date between #{start} and #{end} and b.status = 'CONFIRMED'
            order by b.booking_date, b.start_time
            """)
    List<Booking> findByDateRange(@Param("start") LocalDate start, @Param("end") LocalDate end);

    @Select("select " + COLUMNS + """
            from bookings b
            join labs l on l.id = b.lab_id
            join users u on u.id = b.user_id
            order by b.created_at desc, b.id desc
            limit 200
            """)
    List<Booking> findAll();

    @Select("select " + COLUMNS + """
            from bookings b
            join labs l on l.id = b.lab_id
            join users u on u.id = b.user_id
            where b.status = #{status}
            order by b.created_at desc, b.id desc
            limit 200
            """)
    List<Booking> findByStatus(String status);

    @Select("""
            select count(*) from bookings
            where lab_id = #{labId} and booking_date = #{date} and status = 'CONFIRMED'
              and start_time < #{endTime} and end_time > #{startTime}
            """)
    int countOverlap(Long labId, LocalDate date, LocalTime startTime, LocalTime endTime);

    @Select("""
            select count(*) from bookings
            where user_id = #{userId} and booking_date = #{date} and status = 'CONFIRMED'
              and start_time < #{endTime} and end_time > #{startTime}
            """)
    int countUserOverlap(Long userId, LocalDate date, LocalTime startTime, LocalTime endTime);

    @Insert("""
            insert into bookings(user_id, lab_id, booking_date, start_time, end_time,
                                 purpose, status, smart_score, recommendation_reason)
            values(#{userId}, #{labId}, #{bookingDate}, #{startTime}, #{endTime},
                   #{purpose}, #{status}, #{smartScore}, #{recommendationReason})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Booking booking);

    @Insert("""
            insert into bookings(user_id, lab_id, booking_date, start_time, end_time,
                                 purpose, status, smart_score, recommendation_reason)
            values(#{userId}, #{labId}, #{bookingDate}, #{startTime}, #{endTime},
                   #{purpose}, 'REJECTED', 70, #{reason})
            """)
    int insertRejected(@Param("userId") Long userId,
                       @Param("labId") Long labId,
                       @Param("bookingDate") LocalDate bookingDate,
                       @Param("startTime") LocalTime startTime,
                       @Param("endTime") LocalTime endTime,
                       @Param("purpose") String purpose,
                       @Param("reason") String reason);

    @Update("""
            update bookings set status = 'CANCELLED'
            where id = #{id} and user_id = #{userId} and status in ('CONFIRMED', 'PENDING')
            """)
    int cancel(@Param("id") Long id, @Param("userId") Long userId);

    @Update("""
            update bookings
            set status = 'CONFIRMED', approver_id = #{approverId},
                approved_at = now(), reject_reason = null
            where id = #{id} and status = 'PENDING'
            """)
    int approve(@Param("id") Long id, @Param("approverId") Long approverId);

    @Update("""
            update bookings
            set status = 'REJECTED', approver_id = #{approverId},
                approved_at = now(), reject_reason = #{reason}
            where id = #{id} and status = 'PENDING'
            """)
    int reject(@Param("id") Long id,
               @Param("approverId") Long approverId,
               @Param("reason") String reason);

    @Select("select count(*) from bookings where status = 'PENDING'")
    int countPendingAll();

    @Select("select count(*) from bookings where booking_date >= curdate() and status = 'CONFIRMED'")
    int countUpcoming();

    @Select("select count(*) from bookings where booking_date = curdate() and status = 'CONFIRMED'")
    int countToday();

    @Select("""
            select count(*) from bookings
            where status = 'CONFIRMED'
              and booking_date >= curdate()
              and booking_date < date_add(curdate(), interval 7 day)
            """)
    int countWeek();

    @Select("select count(*) from bookings where booking_date >= curdate() and status = 'CONFIRMED' and smart_score < 70")
    int countNeedAttention();

    @Select("select count(*) from bookings where status = 'REJECTED'")
    int countRejectedTotal();

    @Select("select count(*) from bookings where status = 'REJECTED' and date(created_at) = curdate()")
    int countRejectedToday();

    @Select("""
            select booking_date date, count(*) total from bookings
            where booking_date >= curdate()
              and booking_date < date_add(curdate(), interval 7 day)
              and status = 'CONFIRMED'
            group by booking_date
            order by booking_date
            """)
    List<Map<String, Object>> dailyStats();

    @Update("""
            update bookings set check_in_time = now()
            where id = #{id} and user_id = #{userId}
              and status = 'CONFIRMED' and check_in_time is null
            """)
    int checkIn(@Param("id") Long id, @Param("userId") Long userId);

    @Select("select " + COLUMNS + """
            from bookings b
            join labs l on l.id = b.lab_id
            join users u on u.id = b.user_id
            where b.status = 'CONFIRMED' and b.check_in_time is null
              and b.booking_date = curdate() and b.end_time <= curtime()
            """)
    List<Booking> findEndedUncheckedToday();

    @Update("update bookings set status = 'NO_SHOW' where id = #{id} and status = 'CONFIRMED'")
    int markNoShow(Long id);

    @Select("select count(*) from bookings where user_id = #{userId} and status = 'NO_SHOW'")
    int countNoShow(Long userId);

    @Select("select " + COLUMNS + """
            from bookings b
            join labs l on l.id = b.lab_id
            join users u on u.id = b.user_id
            where b.status = 'CONFIRMED' and b.remind_sent = 0
              and b.booking_date = curdate()
              and b.start_time > curtime()
              and b.start_time <= addtime(curtime(), '01:00:00')
            """)
    List<Booking> findDueReminders();

    @Update("update bookings set remind_sent = 1 where id = #{id} and remind_sent = 0")
    int markReminded(Long id);

    String PAGE_WHERE = """
            <where>
              b.user_id = #{userId}
              <if test="status != null and status != ''">and b.status = #{status}</if>
              <if test="keyword != null and keyword != ''">
                and (l.name like concat('%', #{keyword}, '%')
                     or b.purpose like concat('%', #{keyword}, '%'))
              </if>
              <if test="scope == 'upcoming'">
                and (b.status = 'PENDING'
                     or (b.status = 'CONFIRMED'
                         and (b.booking_date &gt; curdate()
                              or (b.booking_date = curdate() and b.end_time &gt; curtime()))))
              </if>
              <if test="scope == 'completed'">
                and b.status = 'CONFIRMED'
                and (b.booking_date &lt; curdate()
                     or (b.booking_date = curdate() and b.end_time &lt;= curtime()))
              </if>
            </where>
            """;

    @Select("<script>select " + COLUMNS + """
            from bookings b
            join labs l on l.id = b.lab_id
            join users u on u.id = b.user_id
            """ + PAGE_WHERE + """
            order by b.booking_date desc, b.start_time desc, b.id desc
            limit #{offset}, #{size}
            </script>""")
    List<Booking> findPage(@Param("userId") Long userId,
                           @Param("status") String status,
                           @Param("scope") String scope,
                           @Param("keyword") String keyword,
                           @Param("offset") int offset,
                           @Param("size") int size);

    @Select("<script>select count(*) from bookings b join labs l on l.id = b.lab_id "
            + PAGE_WHERE + "</script>")
    long countPage(@Param("userId") Long userId,
                   @Param("status") String status,
                   @Param("scope") String scope,
                   @Param("keyword") String keyword);
}
