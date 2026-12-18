package com.commonplant.garden.memo.service;

import com.commonplant.garden.common.exception.BusinessException;
import com.commonplant.garden.common.exception.ErrorCode;
import com.commonplant.garden.memo.dto.MemoRequest;
import com.commonplant.garden.memo.dto.MemoResponse;
import com.commonplant.garden.memo.entity.Memo;
import com.commonplant.garden.memo.exception.MemoErrorCode;
import com.commonplant.garden.memo.repository.MemoRepository;
import com.commonplant.garden.place.entity.Place;
import com.commonplant.garden.place.service.PlaceService;
import com.commonplant.garden.plant.entity.Plant;
import com.commonplant.garden.plant.exception.PlantErrorCode;
import com.commonplant.garden.plant.service.PlantService;
import com.commonplant.garden.image.service.ImageService;
import com.commonplant.garden.image.service.ImagePath;
import com.commonplant.garden.user.entity.User;
import com.commonplant.garden.user.service.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class MemoServiceImplTest {

    private static final String WRITER = "writer-nano-id";
    private static final String MEMBER = "member-nano-id";
    private static final Long PLANT_ID = 1L;
    private static final Long MEMO_ID = 10L;
    private static final String OLD_KEY = "images/places/Abcdef/plants/1/memos/10/old.png";
    private static final String NEW_KEY = "images/places/Abcdef/plants/1/memos/10/new.png";
    private static final ImagePath MEMO_PATH = ImagePath.memo("Abcdef", PLANT_ID, MEMO_ID);
    private static final MockMultipartFile IMAGE =
            new MockMultipartFile("image", "a.png", "image/png", new byte[]{1});

    @Mock private MemoRepository memoRepository;
    @Mock private PlantService plantService;
    @Mock private PlaceService placeService;
    @Mock private UserServiceImpl userService;
    @Mock private ImageService imageService;
    @InjectMocks private MemoServiceImpl memoService;

    private User writer;

    @BeforeEach
    void setUp() {
        writer = User.builder().nanoId(WRITER).name("커먼플랜트").email("a@example.com").build();

        Plant plant = Plant.builder().placeId(5L).nickname("몬테").build();
        ReflectionTestUtils.setField(plant, "plantIdx", PLANT_ID);
        lenient().when(plantService.getAccessiblePlant(any(), any())).thenReturn(plant);

        Place place = mock(Place.class);
        lenient().when(place.getCode()).thenReturn("Abcdef");
        lenient().when(placeService.getPlaceById(5L)).thenReturn(place);
    }

    @Test
    void createMemo_savesBeforeUploadingImage() {
        given(userService.findActiveUserByNanoId(WRITER)).willReturn(writer);
        Memo saved = memo(null);
        given(memoRepository.save(any())).willReturn(saved);
        given(imageService.uploadImage(WRITER, MEMO_PATH, IMAGE)).willReturn(NEW_KEY);

        assertThat(memoService.createMemo(WRITER, PLANT_ID, createRequest("맑음"), IMAGE).getMemoId())
                .isEqualTo(MEMO_ID);
        assertThat(saved.getImageKey()).isEqualTo(NEW_KEY);
    }

    @Test
    void createMemo_deniesNonMember() {
        given(plantService.getAccessiblePlant(MEMBER, PLANT_ID))
                .willThrow(new BusinessException(PlantErrorCode.PLACE_ACCESS_DENIED));

        assertError(() -> memoService.createMemo(MEMBER, PLANT_ID, createRequest("맑음"), null),
                PlantErrorCode.PLACE_ACCESS_DENIED);
        verify(memoRepository, never()).save(any());
    }

    @Test
    void getMemos_marksOnlyOwnMemosAsMine_andCapsSize() {
        PageRequest expected = PageRequest.of(0, 50);
        given(memoRepository.findAllByPlantIdOrderByMemoIdxDesc(PLANT_ID, expected))
                .willReturn(new PageImpl<>(List.of(memo(null)), expected, 1));

        MemoResponse.MemoListResponse asMember = memoService.getMemos(MEMBER, PLANT_ID, -1, 999);
        MemoResponse.MemoListResponse asWriter = memoService.getMemos(WRITER, PLANT_ID, 0, 50);

        assertThat(asMember.getItems().get(0).isMine()).isFalse();
        assertThat(asWriter.getItems().get(0).isMine()).isTrue();
        assertThat(asMember.getSize()).isEqualTo(50);
    }

    @Test
    void getMemo_throwsNotFound_whenMemoIsNotOnPlant() {
        given(memoRepository.findByMemoIdxAndPlantId(MEMO_ID, PLANT_ID)).willReturn(Optional.empty());

        assertError(() -> memoService.getMemo(WRITER, PLANT_ID, MEMO_ID), MemoErrorCode.MEMO_NOT_FOUND);
    }

    @Test
    void updateMemo_updatesContentAndImage() {
        givenMemo(memo(OLD_KEY));
        given(imageService.updateImage(WRITER, MEMO_PATH, OLD_KEY, "requested", IMAGE, MemoErrorCode.INVALID_IMAGE_KEY))
                .willReturn(NEW_KEY);

        MemoResponse.DetailResponse response = memoService.updateMemo(
                WRITER, PLANT_ID, MEMO_ID, updateRequest("수정", "requested"), IMAGE);

        assertThat(response.getContent()).isEqualTo("수정");
        assertThat(response.getImageKey()).isEqualTo(NEW_KEY);
    }

    @Test
    void updateAndDelete_areRejected_whenNotWriter() {
        Memo memo = memo(OLD_KEY);
        givenMemo(memo);

        assertError(() -> memoService.updateMemo(MEMBER, PLANT_ID, MEMO_ID,
                updateRequest("수정", null), null), MemoErrorCode.MEMO_UNAUTHORIZED);
        assertError(() -> memoService.deleteMemo(MEMBER, PLANT_ID, MEMO_ID), MemoErrorCode.MEMO_UNAUTHORIZED);

        verify(memoRepository, never()).delete(any());
        verifyNoInteractions(imageService);
    }

    @Test
    void deleteMemo_deletesImageToo() {
        Memo memo = memo(OLD_KEY);
        givenMemo(memo);

        memoService.deleteMemo(WRITER, PLANT_ID, MEMO_ID);

        verify(imageService).deleteImage(WRITER, OLD_KEY);
        verify(memoRepository).delete(memo);
    }

    private MemoRequest.CreateRequest createRequest(String content) {
        MemoRequest.CreateRequest request = new MemoRequest.CreateRequest();
        ReflectionTestUtils.setField(request, "content", content);
        return request;
    }

    private MemoRequest.UpdateRequest updateRequest(String content, String imageKey) {
        MemoRequest.UpdateRequest request = new MemoRequest.UpdateRequest();
        ReflectionTestUtils.setField(request, "content", content);
        ReflectionTestUtils.setField(request, "imageKey", imageKey);
        return request;
    }

    private void givenMemo(Memo memo) {
        given(memoRepository.findByMemoIdxAndPlantId(MEMO_ID, PLANT_ID)).willReturn(Optional.of(memo));
    }

    private Memo memo(String imageKey) {
        Memo memo = Memo.builder().plantId(PLANT_ID).writer(writer).content("맑음").build();
        ReflectionTestUtils.setField(memo, "memoIdx", MEMO_ID);
        memo.updateImageKey(imageKey);
        return memo;
    }

    private void assertError(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode errorCode) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(errorCode));
    }
}
