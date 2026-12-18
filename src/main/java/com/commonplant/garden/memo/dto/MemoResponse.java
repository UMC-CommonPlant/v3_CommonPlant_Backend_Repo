package com.commonplant.garden.memo.dto;

import com.commonplant.garden.memo.entity.Memo;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

public class MemoResponse {

    @Getter
    @Builder
    @Schema(name = "MemoCreateResponse", description = "메모 생성 응답")
    public static class CreateResponse {
        @Schema(description = "생성된 메모 ID", example = "12")
        private Long memoId;

        public static CreateResponse from(Memo memo) {
            return CreateResponse.builder()
                    .memoId(memo.getMemoIdx())
                    .build();
        }
    }

    @Getter
    @Builder
    @Schema(name = "MemoListResponse", description = "페이지네이션된 메모 목록 응답")
    public static class MemoListResponse {
        @Schema(description = "현재 페이지 메모 목록")
        private List<DetailResponse> items;

        @Schema(description = "전체 메모 개수", example = "42")
        private long totalCount;

        @Schema(description = "현재 페이지 번호(0부터 시작)", example = "0")
        private int page;

        @Schema(description = "페이지 크기", example = "20")
        private int size;
    }

    @Getter
    @Builder
    @Schema(name = "MemoDetailResponse", description = "메모 상세 응답")
    public static class DetailResponse {
        @Schema(description = "메모 ID", example = "12")
        private Long memoId;

        @Schema(description = "메모 내용", example = "오늘도 맑음")
        private String content;

        @Schema(description = "메모 이미지 key", example = "images/places/Abc123/plants/1/memos/12/a1b2.png", nullable = true)
        private String imageKey;

        @Schema(description = "메모 이미지 URL", nullable = true)
        private String imageUrl;

        @Schema(description = "작성 일시", example = "2026-12-16T10:00:00")
        private LocalDateTime createdAt;

        @Schema(description = "작성자")
        private Writer writer;

        @Schema(description = "요청한 사용자가 작성한 메모인지 여부", example = "true")
        private boolean mine;

        public static DetailResponse of(Memo memo, String nanoId, String imageUrl, String writerImageUrl) {
            return DetailResponse.builder()
                    .memoId(memo.getMemoIdx())
                    .content(memo.getContent())
                    .imageKey(memo.getImageKey())
                    .imageUrl(imageUrl)
                    .createdAt(memo.getCreatedAt())
                    .writer(Writer.builder()
                            .name(memo.getWriter().getName())
                            .imageUrl(writerImageUrl)
                            .build())
                    .mine(memo.isWrittenBy(nanoId))
                    .build();
        }
    }

    @Getter
    @Builder
    @Schema(name = "MemoWriter", description = "메모 작성자")
    public static class Writer {
        @Schema(description = "작성자 이름", example = "커먼플랜트")
        private String name;

        @Schema(description = "작성자 프로필 이미지 URL", nullable = true)
        private String imageUrl;
    }
}
