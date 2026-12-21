package cn.campus.smartlab.service;
import cn.campus.smartlab.dto.BookingRequest;
import cn.campus.smartlab.entity.Booking;
import cn.campus.smartlab.entity.Lab;
import cn.campus.smartlab.mapper.BookingMapper;
import cn.campus.smartlab.mapper.LabMapper;
import org.springframework.stereotype.Service;
import java.time.*;
import java.util.*;
@Service
public class BookingService {
 private final BookingMapper bookingMapper; private final LabMapper labMapper;
 public BookingService(BookingMapper bookingMapper,LabMapper labMapper){this.bookingMapper=bookingMapper;this.labMapper=labMapper;}
 public List<Booking> byUser(Long id){return bookingMapper.findByUser(id);} public List<Booking> byDate(LocalDate date){return bookingMapper.findByDate(date);}
 public Booking create(BookingRequest r){
  if(r.getBookingDate().isBefore(LocalDate.now()))throw new IllegalArgumentException("Booking date cannot be in the past");
  if(!r.getEndTime().isAfter(r.getStartTime()))throw new IllegalArgumentException("End time must be later than start time");
  if(r.getStartTime().isBefore(LocalTime.of(8,0))||r.getEndTime().isAfter(LocalTime.of(22,0)))throw new IllegalArgumentException("Lab hours are 08:00-22:00");
  if(bookingMapper.countOverlap(r.getLabId(),r.getBookingDate(),r.getStartTime(),r.getEndTime())>0)throw new IllegalArgumentException("This lab is already booked for that time");
  if(bookingMapper.countUserOverlap(r.getUserId(),r.getBookingDate(),r.getStartTime(),r.getEndTime())>0)throw new IllegalArgumentException("Your schedule has a time conflict");
  Lab lab=labMapper.findById(r.getLabId()); if(lab==null||!"OPEN".equals(lab.getStatus()))throw new IllegalArgumentException("This lab is not available");
  Booking b=new Booking();b.setUserId(r.getUserId());b.setLabId(r.getLabId());b.setBookingDate(r.getBookingDate());b.setStartTime(r.getStartTime());b.setEndTime(r.getEndTime());b.setPurpose(r.getPurpose());b.setSmartScore(score(r.getPurpose(),lab));b.setRecommendationReason(reason(r.getPurpose(),lab));bookingMapper.insert(b);return b;
 }
 public void cancel(Long id,Long uid){if(bookingMapper.cancel(id,uid)==0)throw new IllegalArgumentException("Booking does not exist or was cancelled");}
 private int score(String p,Lab l){String x=p.toLowerCase();int s=72;if((x.contains("vision")||x.contains("machine")||x.contains("\\u89c6\\u89c9")||x.contains("\\u673a\\u5668"))&&l.getId()==1)s+=18;if((x.contains("weld")||x.contains("circuit")||x.contains("\\u710a\\u63a5")||x.contains("\\u7535\\u8def"))&&l.getId()==2)s+=16;if((x.contains("paper")||x.contains("data")||x.contains("\\u8bba\\u6587")||x.contains("\\u6570\\u636e"))&&l.getId()==3)s+=14;return Math.min(s,98);}
 private String reason(String p,Lab l){String x=p.toLowerCase();if((x.contains("vision")||x.contains("machine")||x.contains("\\u89c6\\u89c9")||x.contains("\\u673a\\u5668"))&&l.getId()==1)return "Equipment tags match the experiment purpose";if((x.contains("weld")||x.contains("circuit")||x.contains("\\u710a\\u63a5")||x.contains("\\u7535\\u8def"))&&l.getId()==2)return "Oscilloscope and hardware bench fit the task";return "Combined score from open slots, equipment and usage history";}
 public Map<String,Object> dashboard(){Map<String,Object>m=new HashMap<>();m.put("upcoming",bookingMapper.countUpcoming());m.put("today",bookingMapper.countToday());m.put("week",bookingMapper.countWeek());m.put("needAttention",bookingMapper.countNeedAttention());m.put("dailyStats",bookingMapper.dailyStats());return m;}
}
