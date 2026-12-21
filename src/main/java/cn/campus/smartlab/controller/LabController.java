package cn.campus.smartlab.controller;
import cn.campus.smartlab.dto.ApiResponse; import cn.campus.smartlab.service.LabService; import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/labs") public class LabController {private final LabService s;public LabController(LabService s){this.s=s;}@GetMapping public ApiResponse<?> list(){return ApiResponse.ok(s.list());}@GetMapping("/{id}") public ApiResponse<?> get(@PathVariable Long id){return ApiResponse.ok(s.get(id));}}
