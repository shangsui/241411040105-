package cn.campus.smartlab.controller;
import cn.campus.smartlab.dto.*; import cn.campus.smartlab.service.RecommendationService; import jakarta.validation.Valid; import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/recommendations") public class RecommendationController {private final RecommendationService s;public RecommendationController(RecommendationService s){this.s=s;}@PostMapping public ApiResponse<?> recommend(@Valid @RequestBody RecommendationRequest r){return ApiResponse.ok(s.recommend(r));}}
