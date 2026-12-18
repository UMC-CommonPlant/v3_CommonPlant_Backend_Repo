package com.commonplant.garden.plant.service;

import com.commonplant.garden.memo.service.MemoCleaner;
import com.commonplant.garden.place.entity.Place;
import com.commonplant.garden.place.service.PlaceService;
import com.commonplant.garden.plant.entity.Plant;
import com.commonplant.garden.plant.entity.PlantRepository;
import com.commonplant.garden.plant.dto.PlantRequest;
import com.commonplant.garden.image.service.ImageService;
import com.commonplant.garden.image.service.ImagePath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PlantServiceImplTest {

    @Mock private PlantRepository plantRepository;
    @Mock private PlaceService placeService;
    @Mock private ImageService imageService;
    @Mock private MemoCleaner memoCleaner;
    @InjectMocks private PlantServiceImpl plantService;

    @Test
    void deletePlant_deletesMemosAndImage() {
        Place place = mock(Place.class);
        given(place.getPlaceIdx()).willReturn(5L);
        given(placeService.getPlaceByCode("Abcdef")).willReturn(place);
        Plant plant = Plant.builder().placeId(5L).nickname("몬테").imageKey("images/plant.png").build();
        ReflectionTestUtils.setField(plant, "plantIdx", 1L);
        given(plantRepository.findById(1L)).willReturn(Optional.of(plant));

        plantService.deletePlant("nano", "Abcdef", 1L);

        verify(memoCleaner).deleteAllByPlantIds("nano", List.of(1L));
        verify(imageService).deleteImage("nano", "images/plant.png");
        verify(plantRepository).delete(plant);
    }

    @Test
    void createPlant_savesBeforeUploading_soThatPathHasPlantId() {
        Place place = mock(Place.class);
        given(place.getCode()).willReturn("Abcdef");
        given(placeService.getPlaceByCode("Abcdef")).willReturn(place);
        Plant saved = Plant.builder().placeId(5L).nickname("몬테").build();
        ReflectionTestUtils.setField(saved, "plantIdx", 1L);
        given(plantRepository.save(any())).willReturn(saved);
        MockMultipartFile image = new MockMultipartFile("image", "a.png", "image/png", new byte[]{1});
        given(imageService.uploadImage("nano", ImagePath.plant("Abcdef", 1L), image)).willReturn("new-key");
        PlantRequest.CreateRequest request = new PlantRequest.CreateRequest();
        ReflectionTestUtils.setField(request, "placeCode", "Abcdef");

        plantService.createPlant("nano", request, image);

        assertThat(saved.getImageKey()).isEqualTo("new-key");
    }
}
