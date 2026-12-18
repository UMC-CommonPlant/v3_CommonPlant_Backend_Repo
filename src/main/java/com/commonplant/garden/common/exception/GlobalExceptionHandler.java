package com.commonplant.garden.common.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
//import org.springframework.security.access.AccessDeniedException;
//import org.springframework.security.core.AuthenticationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 400 - @Valid, @Validated 바인딩 에러
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    protected ResponseEntity<ErrorResponse> handleMethodArgumentNotValidException(
            MethodArgumentNotValidException e, HttpServletRequest request) {

        log.warn("[{}] {} - Validation failed: {}",
                request.getMethod(), request.getRequestURI(), e.getMessage());

        ErrorCode errorCode = CommonErrorCode.INVALID_INPUT_VALUE;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode, e.getBindingResult()));
    }

    /**
     * 400 - @ModelAttribute 바인딩 에러
     */
    @ExceptionHandler(BindException.class)
    protected ResponseEntity<ErrorResponse> handleBindException(
            BindException e, HttpServletRequest request) {

        log.warn("[{}] {} - Bind failed: {}",
                request.getMethod(), request.getRequestURI(), e.getMessage());

        ErrorCode errorCode = CommonErrorCode.INVALID_INPUT_VALUE;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode, e.getBindingResult()));
    }

    /**
     * 400 - 요청 파라미터 타입 불일치
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    protected ResponseEntity<ErrorResponse> handleMethodArgumentTypeMismatchException(
            MethodArgumentTypeMismatchException e, HttpServletRequest request) {

        log.warn("[{}] {} - Type mismatch: {}",
                request.getMethod(), request.getRequestURI(), e.getMessage());

        ErrorCode errorCode = CommonErrorCode.INVALID_TYPE_VALUE;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode, e));
    }

    /**
     * 400 - 필수 파라미터 누락
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    protected ResponseEntity<ErrorResponse> handleMissingServletRequestParameterException(
            MissingServletRequestParameterException e, HttpServletRequest request) {

        log.warn("[{}] {} - Missing parameter: {}",
                request.getMethod(), request.getRequestURI(), e.getMessage());

        String message = String.format("'%s' 파라미터는 필수입니다.", e.getParameterName());
        ErrorCode errorCode = CommonErrorCode.MISSING_REQUEST_PARAMETER;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode, message));
    }

    /**
     * 400 - 요청 본문을 읽을 수 없음 (잘못된 JSON, 정의되지 않은 enum 값 등)
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    protected ResponseEntity<ErrorResponse> handleHttpMessageNotReadableException(
            HttpMessageNotReadableException e, HttpServletRequest request) {

        log.warn("[{}] {} - Unreadable body: {}",
                request.getMethod(), request.getRequestURI(), e.getMessage());

        ErrorCode errorCode = CommonErrorCode.INVALID_INPUT_VALUE;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode));
    }

    /**
     * 400 - multipart 필수 파트 누락
     */
    @ExceptionHandler(MissingServletRequestPartException.class)
    protected ResponseEntity<ErrorResponse> handleMissingServletRequestPartException(
            MissingServletRequestPartException e, HttpServletRequest request) {

        log.warn("[{}] {} - Missing part: {}",
                request.getMethod(), request.getRequestURI(), e.getMessage());

        String message = String.format("'%s' 파트는 필수입니다.", e.getRequestPartName());
        ErrorCode errorCode = CommonErrorCode.MISSING_REQUEST_PARAMETER;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode, message));
    }

    /**
     * 400 - multipart 요청 형식 오류 (boundary 누락 등). 용량 초과는 MaxUploadSizeExceededException 에서 처리한다.
     */
    @ExceptionHandler(MultipartException.class)
    protected ResponseEntity<ErrorResponse> handleMultipartException(
            MultipartException e, HttpServletRequest request) {

        log.warn("[{}] {} - Malformed multipart request: {}",
                request.getMethod(), request.getRequestURI(), e.getMessage());

        ErrorCode errorCode = CommonErrorCode.INVALID_INPUT_VALUE;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode));
    }

    /**
     * 401 - 인증 실패 (Spring Security)
     */
    /*
    @ExceptionHandler(AuthenticationException.class)
    protected ResponseEntity<ErrorResponse> handleAuthenticationException(
            AuthenticationException e, HttpServletRequest request) {

        log.warn("[{}] {} - Authentication failed: {}",
                request.getMethod(), request.getRequestURI(), e.getMessage());

        ErrorCode errorCode = CommonErrorCode.UNAUTHORIZED;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode));
    }
     */

    /**
     * 403 - 인가 실패 (Spring Security)
     */
    /*
    @ExceptionHandler(AccessDeniedException.class)
    protected ResponseEntity<ErrorResponse> handleAccessDeniedException(
            AccessDeniedException e, HttpServletRequest request) {

        log.warn("[{}] {} - Access denied: {}",
                request.getMethod(), request.getRequestURI(), e.getMessage());

        ErrorCode errorCode = CommonErrorCode.ACCESS_DENIED;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode));
    }
    */

    /**
     * 404 - 핸들러 없음
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    protected ResponseEntity<ErrorResponse> handleNoHandlerFoundException(
            NoHandlerFoundException e, HttpServletRequest request) {

        log.warn("[{}] {} - No handler found",
                request.getMethod(), request.getRequestURI());

        ErrorCode errorCode = CommonErrorCode.ENTITY_NOT_FOUND;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode));
    }

    /**
     * 404 - 존재하지 않는 URL
     */
    @ExceptionHandler(NoResourceFoundException.class)
    protected ResponseEntity<ErrorResponse> handleNoResourceFoundException(
            NoResourceFoundException e, HttpServletRequest request) {

        log.warn("[{}] {} - No resource found: {}",
                request.getMethod(), request.getRequestURI(), e.getMessage());

        ErrorCode errorCode = CommonErrorCode.ENTITY_NOT_FOUND;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode));
    }

    /**
     * 405 - 허용되지 않는 HTTP Method
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    protected ResponseEntity<ErrorResponse> handleHttpRequestMethodNotSupportedException(
            HttpRequestMethodNotSupportedException e, HttpServletRequest request) {

        log.warn("[{}] {} - Method not allowed",
                request.getMethod(), request.getRequestURI());

        ErrorCode errorCode = CommonErrorCode.METHOD_NOT_ALLOWED;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode));
    }

    /**
     * 413 - 업로드 용량 초과 (spring.servlet.multipart)
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    protected ResponseEntity<ErrorResponse> handleMaxUploadSizeExceededException(
            MaxUploadSizeExceededException e, HttpServletRequest request) {

        log.warn("[{}] {} - Upload too large: {}",
                request.getMethod(), request.getRequestURI(), e.getMessage());

        ErrorCode errorCode = CommonErrorCode.PAYLOAD_TOO_LARGE;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode));
    }

    /**
     * 415 - 지원하지 않는 Content-Type
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    protected ResponseEntity<ErrorResponse> handleHttpMediaTypeNotSupportedException(
            HttpMediaTypeNotSupportedException e, HttpServletRequest request) {

        log.warn("[{}] {} - Unsupported media type: {}",
                request.getMethod(), request.getRequestURI(), e.getMessage());

        ErrorCode errorCode = CommonErrorCode.UNSUPPORTED_MEDIA_TYPE;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode));
    }

    /**
     * 비즈니스 예외 — 모든 도메인 예외 통합 처리
     */
    @ExceptionHandler(BusinessException.class)
    protected ResponseEntity<ErrorResponse> handleBusinessException(
            BusinessException e, HttpServletRequest request) {

        // 4xx → warn, 5xx → error 로 로그 레벨 분리
        if (e.getErrorCode().is5xxError()) {
            log.error("[{}] {} - BusinessException [{}]: {}",
                    request.getMethod(), request.getRequestURI(),
                    e.getErrorCode().getCode(), e.getMessage(), e.getCause());
        } else {
            log.warn("[{}] {} - BusinessException [{}]: {}",
                    request.getMethod(), request.getRequestURI(),
                    e.getErrorCode().getCode(), e.getMessage());
        }

        ErrorCode errorCode = e.getErrorCode();
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode, e.getMessage()));
    }

    /**
     * 500 - 그 외 모든 예외 (예상치 못한 서버 에러)
     */
    @ExceptionHandler(Exception.class)
    protected ResponseEntity<ErrorResponse> handleException(
            Exception e, HttpServletRequest request) {

        log.error("[{}] {} - Unhandled Exception: ",
                request.getMethod(), request.getRequestURI(), e);

        ErrorCode errorCode = CommonErrorCode.INTERNAL_SERVER_ERROR;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode));
    }
}