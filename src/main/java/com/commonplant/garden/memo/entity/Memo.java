package com.commonplant.garden.memo.entity;

import com.commonplant.garden.common.domain.BaseTime;
import com.commonplant.garden.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 식물에 남기는 메모. 사진은 한 장까지 붙일 수 있다. */
@Getter
@Table(name = "memo", indexes = {
        @Index(name = "idx_memo_plant_idx", columnList = "plant_idx"),
        @Index(name = "idx_memo_user_idx", columnList = "user_idx")
})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class Memo extends BaseTime {

    public static final int CONTENT_MAX_LENGTH = 200;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "memo_idx")
    private Long memoIdx;

    // 식물 삭제 시 메모도 DB 제약이 아니라 MemoCleaner 로 삭제한다.
    @Column(name = "plant_idx", nullable = false)
    private Long plantId;

    // 탈퇴 시 사진까지 지워야 하므로 CASCADE 를 걸지 않고 MemoCleaner 로 삭제한다.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_idx", nullable = false)
    private User writer;

    @Column(name = "content", nullable = false, length = CONTENT_MAX_LENGTH)
    private String content;

    /** 저장소의 이미지 key. URL 이 아니므로 응답에는 ImageService.getImageUrl 로 변환해 넣는다. */
    @Column(name = "image_key")
    private String imageKey;

    @Builder
    public Memo(Long plantId, User writer, String content) {
        this.plantId = plantId;
        this.writer = writer;
        this.content = content;
    }

    public void updateContent(String content) {
        this.content = content;
    }

    /** 이미지 key 교체. null 이면 이미지 제거를 의미한다. */
    public void updateImageKey(String imageKey) {
        this.imageKey = imageKey;
    }

    public boolean isWrittenBy(String nanoId) {
        return writer.getNanoId().equals(nanoId);
    }
}
