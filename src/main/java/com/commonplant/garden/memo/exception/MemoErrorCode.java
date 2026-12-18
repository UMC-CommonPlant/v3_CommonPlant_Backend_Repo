package com.commonplant.garden.memo.exception;

import com.commonplant.garden.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum MemoErrorCode implements ErrorCode {
    MEMO_NOT_FOUND(HttpStatus.NOT_FOUND, "M001", "메모를 찾을 수 없습니다."),
    MEMO_UNAUTHORIZED(HttpStatus.FORBIDDEN, "M002", "본인이 작성한 메모만 수정하거나 삭제할 수 있습니다."),
    INVALID_IMAGE_KEY(HttpStatus.BAD_REQUEST, "M003", "메모 이미지가 올바르지 않습니다.");

    private final HttpStatus status;
    private final String code;
    private final String message;
}
