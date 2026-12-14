package cn.zhilian.hub.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.ErrorResponse;
import org.slf4j.*;
import java.util.*;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> handle(Exception ex, HttpServletRequest request) {
        int status = 500;
        String message = "系统异常，请稍后重试";
        if (ex instanceof BizException e) {
            status=e.status;
            message=e.getMessage();
        } else if (ex instanceof DataIntegrityViolationException) {
            status=409;
            message="数据已存在或违反数据库约束";
        } else if (ex instanceof NoResourceFoundException || ex instanceof NoSuchElementException) {
            status=404;
            message="资源不存在";
        } else if (ex instanceof ErrorResponse e) {
            status=e.getStatusCode().value();
            message="请检查请求参数及请求方式";
        } else if (ex instanceof IllegalArgumentException || ex instanceof org.springframework.beans.TypeMismatchException
                || ex instanceof org.springframework.http.converter.HttpMessageNotReadableException) {
            status=400;
            message="参数格式或取值不正确";
        } else {
            log.error("Request failed: {}",ex.getClass().getName());
        }
        Object response=request.getRequestURI().startsWith("/v1/")
                ? openError(status,message) : new Result<>(status,message,null);
        return ResponseEntity.status(status).body(response);
    }

    public static Object openError(int status,String message) {
        return Map.of("error",Map.of("message",message,"type",status>=500?"server_error":"invalid_request_error","code",status));
    }
}
