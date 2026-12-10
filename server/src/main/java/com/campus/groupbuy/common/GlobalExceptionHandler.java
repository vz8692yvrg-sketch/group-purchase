package com.campus.groupbuy.common;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 全局异常处理器：业务异常与系统异常分开处理
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 入参校验失败：返回字段级错误信息 */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public Result<Map<String, String>> handleValid(BindException e) {
        Map<String, String> errors = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors()
                .forEach(fe -> errors.putIfAbsent(fe.getField(), fe.getDefaultMessage()));
        Result<Map<String, String>> result = Result.fail(ResultCode.PARAM_ERROR.getCode(),
                "参数校验失败：" + errors.entrySet().stream()
                        .map(en -> en.getKey() + "-" + en.getValue())
                        .collect(Collectors.joining("; ")));
        result.setData(errors);
        return result;
    }

    /** 单参数校验失败 */
    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> handleConstraint(ConstraintViolationException e) {
        return Result.fail(ResultCode.PARAM_ERROR.getCode(), e.getMessage());
    }

    /** 业务异常：按业务码映射 HTTP 状态，限流 429、越权 403、未登录 401 */
    @ExceptionHandler(BizException.class)
    public Result<Void> handleBiz(BizException e, HttpServletResponse response) {
        log.warn("业务异常 code={} message={}", e.getCode(), e.getMessage());
        switch (e.getCode()) {
            case 40101 -> response.setStatus(401);
            case 40301 -> response.setStatus(403);
            case 42901 -> response.setStatus(429);
            default -> response.setStatus(200);
        }
        return Result.fail(e.getCode(), e.getMessage());
    }

    /** 越权访问 */
    @ExceptionHandler(AccessDeniedException.class)
    public Result<Void> handleAccessDenied(AccessDeniedException e, HttpServletResponse response) {
        log.warn("越权访问：{}", e.getMessage());
        response.setStatus(403);
        return Result.fail(ResultCode.FORBIDDEN);
    }

    /** 唯一约束冲突：一人一单、重复核销、重复回调都会走到这里 */
    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicate(DuplicateKeyException e) {
        log.warn("唯一约束冲突：{}", e.getMessage());
        return Result.fail(ResultCode.DUPLICATE);
    }

    /** 兜底：系统异常，记录堆栈但不返回给前端 */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleOther(Exception e) {
        log.error("系统异常", e);
        return Result.fail(ResultCode.SYSTEM_ERROR);
    }
}
