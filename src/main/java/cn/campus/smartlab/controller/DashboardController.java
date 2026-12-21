package cn.campus.smartlab.controller;
import cn.campus.smartlab.dto.ApiResponse; import cn.campus.smartlab.service.BookingService; import org.springframework.web.bind.annotation.*; import java.util.Map;
@RestController @RequestMapping("/api") public class DashboardController {private final BookingService s;public DashboardController(BookingService s){this.s=s;}@GetMapping("/dashboard") public ApiResponse<?> dashboard(){return ApiResponse.ok(s.dashboard());}@GetMapping("/health") public ApiResponse<?> health(){return ApiResponse.ok("UP",Map.of("service","smart-lab-scheduler"));}}
