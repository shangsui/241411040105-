package cn.campus.smartlab.exception;
import cn.campus.smartlab.dto.ApiResponse; import org.springframework.web.bind.annotation.*;
@RestControllerAdvice public class GlobalExceptionHandler {@ExceptionHandler(Exception.class) public ApiResponse<?> handle(Exception e){return ApiResponse.fail(e.getMessage()==null?"系统暂时无法完成操作":e.getMessage());}}
