package com.commonplant.garden.memo.dto;

import com.commonplant.garden.memo.entity.Memo;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;

public class MemoRequest {

    @Getter
    @NoArgsConstructor
    @Schema(name = "MemoCreateMultipartRequest", description = "메모 생성 multipart 요청")
    public static class CreateMultipartRequest {
        @Schema(description = "메모 생성 정보(JSON)", implementation = CreateRequest.class, requiredMode = Schema.RequiredMode.REQUIRED)
        private CreateRequest memo;

        @Schema(description = "메모 이미지 파일(선택, 1장)", type = "string", format = "binary", nullable = true)
        private String image;
    }

    @Getter
    @NoArgsConstructor
    @Schema(name = "MemoUpdateMultipartRequest", description = "메모 수정 multipart 요청")
    public static class UpdateMultipartRequest {
        @Schema(description = "메모 수정 정보(JSON)", implementation = UpdateRequest.class, requiredMode = Schema.RequiredMode.REQUIRED)
        private UpdateRequest memo;

        @Schema(description = "교체하거나 추가할 이미지 파일(선택, 1장)", type = "string", format = "binary", nullable = true)
        private String image;
    }

    @Getter
    @NoArgsConstructor
    @Schema(name = "MemoCreateRequest", description = "메모 생성 요청")
    public static class CreateRequest {
        @NotBlank(message = "메모 내용은 필수입니다.")
        @Size(max = Memo.CONTENT_MAX_LENGTH, message = "메모 내용은 200자 이하여야 합니다.")
        @Schema(description = "메모 내용(최대 200자)", example = "오늘도 맑음")
        private String content;
    }

    @Getter
    @NoArgsConstructor
    @Schema(name = "MemoUpdateRequest", description = "메모 수정 요청")
    public static class UpdateRequest {
        @NotBlank(message = "메모 내용은 필수입니다.")
        @Size(max = Memo.CONTENT_MAX_LENGTH, message = "메모 내용은 200자 이하여야 합니다.")
        @Schema(description = "메모 내용(최대 200자)", example = "새 잎이 올라옴")
        private String content;

        @Schema(description = "현재 이미지 key. 새 파일이 없을 때 기존 key와 같으면 유지하고, 없거나 null이면 사진을 삭제합니다.",
                example = "images/places/Abc123/plants/1/memos/12/a1b2.png", nullable = true)
        private String imageKey;
    }
}
