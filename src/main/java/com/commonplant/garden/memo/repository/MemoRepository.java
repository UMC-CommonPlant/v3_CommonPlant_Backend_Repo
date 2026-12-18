package com.commonplant.garden.memo.repository;

import com.commonplant.garden.memo.entity.Memo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MemoRepository extends JpaRepository<Memo, Long> {

    /** 최신순 목록. 작성자를 함께 조회해 메모마다 쿼리가 나가지 않게 한다. */
    @EntityGraph(attributePaths = "writer")
    Page<Memo> findAllByPlantIdOrderByMemoIdxDesc(Long plantId, Pageable pageable);

    /** 다른 식물의 메모를 조회하지 못하도록 plantId 도 함께 확인한다. */
    @EntityGraph(attributePaths = "writer")
    Optional<Memo> findByMemoIdxAndPlantId(Long memoIdx, Long plantId);

    List<Memo> findAllByPlantIdIn(Collection<Long> plantIds);

    List<Memo> findAllByWriter_NanoId(String nanoId);
}
