package com.commonplant.garden.memo.controller;

import com.commonplant.garden.common.dto.JsonResponse;
import com.commonplant.garden.memo.dto.MemoRequest;
import com.commonplant.garden.memo.service.MemoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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

@RestController
@RequestMapping("/memo/{plantId}")
@RequiredArgsConstructor
public class MemoController implements MemoControllerDocs {

    private final MemoService memoService;

    @Override
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<JsonResponse> createMemo(
            @AuthenticationPrincipal String nanoId,
            @PathVariable("plantId") Long plantId,
            @Valid @RequestPart("memo") MemoRequest.CreateRequest request,
            @RequestPart(value = "image", required = false) MultipartFile image
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(new JsonResponse(true, 201, "createMemo",
                memoService.createMemo(nanoId, plantId, request, image)));
    }

    @Override
    @GetMapping
    public ResponseEntity<JsonResponse> getMemos(
            @AuthenticationPrincipal String nanoId,
            @PathVariable("plantId") Long plantId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(new JsonResponse(true, 200, "getMemos",
                memoService.getMemos(nanoId, plantId, page, size)));
    }

    @Override
    @GetMapping("/{memoId}")
    public ResponseEntity<JsonResponse> getMemo(
            @AuthenticationPrincipal String nanoId,
            @PathVariable("plantId") Long plantId,
            @PathVariable("memoId") Long memoId
    ) {
        return ResponseEntity.ok(new JsonResponse(true, 200, "getMemo",
                memoService.getMemo(nanoId, plantId, memoId)));
    }

    @Override
    @PutMapping(value = "/{memoId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<JsonResponse> updateMemo(
            @AuthenticationPrincipal String nanoId,
            @PathVariable("plantId") Long plantId,
            @PathVariable("memoId") Long memoId,
            @Valid @RequestPart("memo") MemoRequest.UpdateRequest request,
            @RequestPart(value = "image", required = false) MultipartFile image
    ) {
        return ResponseEntity.ok(new JsonResponse(true, 200, "updateMemo",
                memoService.updateMemo(nanoId, plantId, memoId, request, image)));
    }

    @Override
    @DeleteMapping("/{memoId}")
    public ResponseEntity<JsonResponse> deleteMemo(
            @AuthenticationPrincipal String nanoId,
            @PathVariable("plantId") Long plantId,
            @PathVariable("memoId") Long memoId
    ) {
        memoService.deleteMemo(nanoId, plantId, memoId);
        return ResponseEntity.ok(new JsonResponse(true, 200, "deleteMemo", null));
    }
}
