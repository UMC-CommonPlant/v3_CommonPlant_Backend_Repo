package com.commonplant.garden.memo.service;

import com.commonplant.garden.memo.entity.Memo;
import com.commonplant.garden.memo.repository.MemoRepository;
import com.commonplant.garden.image.service.ImageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class MemoCleanerTest {

    private static final String NANO_ID = "user-nano-id";

    @Mock private MemoRepository memoRepository;
    @Mock private ImageService imageService;
    @InjectMocks private MemoCleaner memoCleaner;

    @Test
    void deletesMemosWithImages() {
        Memo withImage = Memo.builder().plantId(1L).content("a").build();
        withImage.updateImageKey("images/a.png");
        List<Memo> memos = List.of(withImage, Memo.builder().plantId(1L).content("b").build());
        given(memoRepository.findAllByWriter_NanoId(NANO_ID)).willReturn(memos);

        memoCleaner.deleteAllByWriter(NANO_ID);

        verify(imageService).deleteImage(NANO_ID, "images/a.png");
        verify(memoRepository).deleteAll(memos);
    }

    @Test
    void doesNothing_whenNoPlants() {
        memoCleaner.deleteAllByPlantIds(NANO_ID, List.of());

        verifyNoInteractions(memoRepository, imageService);
    }
}
