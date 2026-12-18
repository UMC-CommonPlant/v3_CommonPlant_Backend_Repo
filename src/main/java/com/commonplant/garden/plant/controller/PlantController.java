package com.commonplant.garden.plant.controller;

import com.commonplant.garden.common.dto.JsonResponse;
import com.commonplant.garden.common.exception.BusinessException;
import com.commonplant.garden.plant.dto.PlantRequest;
import com.commonplant.garden.plant.dto.PlantResponse;
import com.commonplant.garden.plant.exception.PlantErrorCode;
import com.commonplant.garden.plant.service.PlantService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Part;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Set;
import java.util.stream.Collectors;

@RequiredArgsConstructor
@RestController
@RequestMapping("/plants")
public class PlantController implements PlantControllerDocs {

    private final PlantService plantService;
    private final ObjectMapper objectMapper;
    private final Validator validator;

    @Override
    @DeleteMapping("/{plantId}")
    public ResponseEntity<JsonResponse> deletePlant(
            @AuthenticationPrincipal String nanoId,
            @PathVariable("plantId") Long plantId,
            @RequestParam("placeCode") String placeCode
    ) {
        PlantResponse.DeleteResponse response = plantService.deletePlant(nanoId, placeCode, plantId);
        return ResponseEntity.ok(new JsonResponse(true, 200, "deletePlant", response));
    }

    @Override
    @GetMapping("/{plantId}/edit")
    public ResponseEntity<JsonResponse> getPlantEditInfo(
            @AuthenticationPrincipal String nanoId,
            @PathVariable("plantId") Long plantId
    ) {
        PlantResponse.EditInfoResponse response = plantService.getPlantEditInfo(nanoId, plantId);
        return ResponseEntity.ok(new JsonResponse(true, 200, "getPlantEditInfo", response));
    }

    @Override
    @PutMapping(value = "/{plantId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<JsonResponse> updatePlant(
            @AuthenticationPrincipal String nanoId,
            @PathVariable("plantId") Long plantId,
            @RequestParam("placeCode") String placeCode,
            @RequestPart(value = "plant", required = false) Part plant,
            @RequestPart(value = "image", required = false) MultipartFile image
    ) {
        PlantRequest.UpdateRequest request = readJsonPart(plant, PlantRequest.UpdateRequest.class, false);
        PlantResponse.EditInfoResponse response = plantService.updatePlant(nanoId, placeCode, plantId, request, image);
        return ResponseEntity.ok(new JsonResponse(true, 200, "updatePlant", response));
    }

    @Override
    @GetMapping("/{plantId}")
    public ResponseEntity<JsonResponse> getPlant(
            @AuthenticationPrincipal String nanoId,
            @PathVariable("plantId") Long plantId
    ) {
        PlantResponse.DetailResponse response = plantService.getPlant(nanoId, plantId);
        return ResponseEntity.ok(new JsonResponse(true, 200, "getPlant", response));
    }

    @Override
    @GetMapping
    public ResponseEntity<JsonResponse> getPlants(
            @AuthenticationPrincipal String nanoId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size
    ) {
        PlantResponse.PlantListResponse response = plantService.getPlants(nanoId, page, size);
        return ResponseEntity.ok(new JsonResponse(true, 200, "getPlants", response));
    }

    @Override
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<JsonResponse> createPlant(
            @AuthenticationPrincipal String nanoId,
            @RequestPart(value = "plant", required = false) Part plant,
            @RequestPart(value = "image", required = false) MultipartFile image
    ) {
        PlantRequest.CreateRequest request = readJsonPart(plant, PlantRequest.CreateRequest.class, true);
        PlantResponse.CreateResponse response = plantService.createPlant(nanoId, request, image);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new JsonResponse(true, 201, "createPlant", response));
    }

    private <T> T readJsonPart(Part part, Class<T> requestType, boolean required) {
        if (part == null || part.getSize() == 0) {
            if (required) {
                throw new BusinessException(PlantErrorCode.INVALID_PLANT_REQUEST, "plant 파트는 필수입니다.");
            }
            return null;
        }

        validateJsonContentType(part.getContentType());

        try {
            T request = objectMapper.readValue(part.getInputStream(), requestType);
            if (request == null) {
                throw new BusinessException(PlantErrorCode.INVALID_PLANT_JSON);
            }
            validateRequest(request);
            return request;
        } catch (JsonProcessingException e) {
            throw new BusinessException(PlantErrorCode.INVALID_PLANT_JSON, e);
        } catch (IOException e) {
            throw new BusinessException(PlantErrorCode.INVALID_PLANT_JSON, e);
        }
    }

    private void validateJsonContentType(String contentType) {
        if (contentType == null) {
            throw new BusinessException(PlantErrorCode.INVALID_MULTIPART_JSON_CONTENT_TYPE);
        }

        try {
            MediaType mediaType = MediaType.parseMediaType(contentType);
            if (!MediaType.APPLICATION_JSON.includes(mediaType) && !mediaType.getSubtype().endsWith("+json")) {
                throw new BusinessException(PlantErrorCode.INVALID_MULTIPART_JSON_CONTENT_TYPE);
            }
        } catch (InvalidMediaTypeException e) {
            throw new BusinessException(PlantErrorCode.INVALID_MULTIPART_JSON_CONTENT_TYPE);
        }
    }

    private <T> void validateRequest(T request) {
        Set<ConstraintViolation<T>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            String message = violations.stream()
                    .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                    .collect(Collectors.joining(", "));
            throw new BusinessException(PlantErrorCode.INVALID_PLANT_REQUEST, message);
        }
    }
}
