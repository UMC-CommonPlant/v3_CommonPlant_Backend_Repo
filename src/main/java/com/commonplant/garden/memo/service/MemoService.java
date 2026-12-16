package com.commonplant.garden.memo.service;

import com.commonplant.garden.memo.dto.MemoRequest;
import com.commonplant.garden.memo.dto.MemoResponse;
import org.springframework.web.multipart.MultipartFile;

/**
 * 식물 메모. 모든 기능은 식물이 속한 장소의 멤버만 사용할 수 있고, 수정·삭제는 작성자만 가능하다.
 */
public interface MemoService {

    /** 메모 생성. 이미지는 선택 */
    MemoResponse.CreateResponse createMemo(String nanoId, Long plantId, MemoRequest.CreateRequest request, MultipartFile image);

    /** 최신순 목록. page 는 0부터 시작하고, size 가 1보다 작으면 20, 50보다 크면 50으로 맞춘다. */
    MemoResponse.MemoListResponse getMemos(String nanoId, Long plantId, int page, int size);

    /** 메모 상세 조회 */
    MemoResponse.DetailResponse getMemo(String nanoId, Long plantId, Long memoId);

    /** 메모 수정. 새 이미지도 기존 imageKey 도 보내지 않으면 사진이 삭제된다. */
    MemoResponse.DetailResponse updateMemo(String nanoId, Long plantId, Long memoId, MemoRequest.UpdateRequest request, MultipartFile image);

    /** 메모와 사진 삭제 */
    void deleteMemo(String nanoId, Long plantId, Long memoId);
}
