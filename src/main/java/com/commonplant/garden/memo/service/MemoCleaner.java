package com.commonplant.garden.memo.service;

import com.commonplant.garden.memo.entity.Memo;
import com.commonplant.garden.memo.repository.MemoRepository;
import com.commonplant.garden.image.service.ImageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

/**
 * 식물 삭제, 장소 삭제, 회원 탈퇴 때 메모와 사진을 함께 삭제한다.
 *
 * MemoService → PlantService → PlaceService 로 의존하므로, 해당 도메인들이 MemoService 를
 * 주입받으면 순환 참조가 생긴다. 그래서 삭제만 별도 컴포넌트로 분리했다.
 */
@Component
@RequiredArgsConstructor
@Transactional
public class MemoCleaner {

    private final MemoRepository memoRepository;
    private final ImageService imageService;

    /** 식물에 달린 모든 메모 삭제. nanoId 는 삭제를 요청한 활성 사용자 */
    public void deleteAllByPlantIds(String nanoId, Collection<Long> plantIds) {
        if (plantIds.isEmpty()) {
            return;
        }
        deleteAll(nanoId, memoRepository.findAllByPlantIdIn(plantIds));
    }

    /** 사용자가 작성한 모든 메모 삭제. 사용자 행을 삭제하기 전에 호출해야 한다. */
    public void deleteAllByWriter(String nanoId) {
        deleteAll(nanoId, memoRepository.findAllByWriter_NanoId(nanoId));
    }

    private void deleteAll(String nanoId, List<Memo> memos) {
        memos.forEach(memo -> imageService.deleteImage(nanoId, memo.getImageKey()));
        memoRepository.deleteAll(memos);
    }
}
