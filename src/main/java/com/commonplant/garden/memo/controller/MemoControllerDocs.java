package com.commonplant.garden.memo.controller;

import com.commonplant.garden.common.dto.JsonResponse;
import com.commonplant.garden.memo.dto.MemoRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Encoding;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "Memo", description = "식물 메모 API")
@SecurityRequirement(name = "bearerAuth")
public interface MemoControllerDocs {

    String MEMO_EXAMPLE = """
            {
              "timeStamp": "2026-12-16 10:00:00",
              "status": 200,
              "message": "getMemo",
              "result": {
                "memoId": 12,
                "content": "오늘도 맑음",
                "imageKey": "images/places/Abc123/plants/1/memos/12/a1b2.png",
                "imageUrl": "https://garage.example.com/images/places/Abc123/plants/1/memos/12/a1b2.png",
                "createdAt": "2026-12-16T10:00:00",
                "writer": { "name": "커먼플랜트", "imageUrl": null },
                "mine": true
              },
              "success": true
            }
            """;

    /* POST /memo/{plantId} - 메모 생성 */
    @Operation(summary = "메모 생성", description = "식물이 속한 장소의 멤버만 작성할 수 있습니다. 내용은 필수(최대 200자), 사진은 선택(1장)입니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "메모 생성 성공",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            examples = @ExampleObject(name = "success", value = """
                                    {
                                      "timeStamp": "2026-12-16 10:00:00",
                                      "status": 201,
                                      "message": "createMemo",
                                      "result": { "memoId": 12 },
                                      "success": true
                                    }
                                    """))),
            @ApiResponse(responseCode = "400", description = "[C001] 내용이 비었거나 200자 초과 | [S001] 이미지 형식 오류"),
            @ApiResponse(responseCode = "413", description = "[C011] 업로드 용량 초과 (이미지 10MB)"),
            @ApiResponse(responseCode = "403", description = "[P002] 장소 접근 권한 없음"),
            @ApiResponse(responseCode = "404", description = "[P001] 식물 없음")
    })
    @RequestBody(
            required = true,
            content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                    schema = @Schema(implementation = MemoRequest.CreateMultipartRequest.class),
                    encoding = {
                            @Encoding(name = "memo", contentType = MediaType.APPLICATION_JSON_VALUE),
                            @Encoding(name = "image", contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE)
                    })
    )
    ResponseEntity<JsonResponse> createMemo(
            @Parameter(hidden = true) String nanoId,
            @Parameter(description = "식물 ID", example = "1") Long plantId,
            @Parameter(hidden = true) MemoRequest.CreateRequest request,
            @Parameter(hidden = true) MultipartFile image
    );

    /* GET /memo/{plantId} - 메모 목록 조회 */
    @Operation(summary = "메모 목록 조회", description = "식물에 등록된 메모를 최신순으로 조회합니다. 메모가 없으면 빈 목록을 반환합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "메모 목록 조회 성공",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            examples = @ExampleObject(name = "success", value = """
                                    {
                                      "timeStamp": "2026-12-16 10:00:00",
                                      "status": 200,
                                      "message": "getMemos",
                                      "result": {
                                        "items": [
                                          {
                                            "memoId": 12,
                                            "content": "오늘도 맑음",
                                            "imageKey": null,
                                            "imageUrl": null,
                                            "createdAt": "2026-12-16T10:00:00",
                                            "writer": { "name": "커먼플랜트", "imageUrl": null },
                                            "mine": true
                                          }
                                        ],
                                        "totalCount": 1,
                                        "page": 0,
                                        "size": 20
                                      },
                                      "success": true
                                    }
                                    """))),
            @ApiResponse(responseCode = "403", description = "[P002] 장소 접근 권한 없음"),
            @ApiResponse(responseCode = "404", description = "[P001] 식물 없음")
    })
    ResponseEntity<JsonResponse> getMemos(
            @Parameter(hidden = true) String nanoId,
            @Parameter(description = "식물 ID", example = "1") Long plantId,
            @Parameter(description = "페이지 번호(0부터 시작)", example = "0") int page,
            @Parameter(description = "페이지 크기(최대 50)", example = "20") int size
    );

    /* GET /memo/{plantId}/{memoId} - 메모 상세 조회 */
    @Operation(summary = "메모 상세 조회")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "메모 조회 성공",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            examples = @ExampleObject(name = "success", value = MEMO_EXAMPLE))),
            @ApiResponse(responseCode = "403", description = "[P002] 장소 접근 권한 없음"),
            @ApiResponse(responseCode = "404", description = "[P001] 식물 없음 | [M001] 메모 없음")
    })
    ResponseEntity<JsonResponse> getMemo(
            @Parameter(hidden = true) String nanoId,
            @Parameter(description = "식물 ID", example = "1") Long plantId,
            @Parameter(description = "메모 ID", example = "12") Long memoId
    );

    /* PUT /memo/{plantId}/{memoId} - 메모 수정 */
    @Operation(summary = "메모 수정", description = """
            작성자만 수정할 수 있습니다.
            - 사진 유지: memo.imageKey 에 기존 key 를 보냅니다. **보내지 않으면 사진이 삭제됩니다.**
            - 사진 교체·추가: image 파트에 새 파일을 보냅니다.
            - 사진 삭제: image 파트 없이 memo.imageKey 를 null 로 보냅니다.
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "메모 수정 성공",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            examples = @ExampleObject(name = "success", value = MEMO_EXAMPLE))),
            @ApiResponse(responseCode = "400", description = "[C001] 내용이 비었거나 200자 초과 | [M003] 기존과 다른 imageKey | [S001] 이미지 형식 오류"),
            @ApiResponse(responseCode = "413", description = "[C011] 업로드 용량 초과 (이미지 10MB)"),
            @ApiResponse(responseCode = "403", description = "[P002] 장소 접근 권한 없음 | [M002] 작성자가 아님"),
            @ApiResponse(responseCode = "404", description = "[P001] 식물 없음 | [M001] 메모 없음")
    })
    @RequestBody(
            required = true,
            content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                    schema = @Schema(implementation = MemoRequest.UpdateMultipartRequest.class),
                    encoding = {
                            @Encoding(name = "memo", contentType = MediaType.APPLICATION_JSON_VALUE),
                            @Encoding(name = "image", contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE)
                    })
    )
    ResponseEntity<JsonResponse> updateMemo(
            @Parameter(hidden = true) String nanoId,
            @Parameter(description = "식물 ID", example = "1") Long plantId,
            @Parameter(description = "메모 ID", example = "12") Long memoId,
            @Parameter(hidden = true) MemoRequest.UpdateRequest request,
            @Parameter(hidden = true) MultipartFile image
    );

    /* DELETE /memo/{plantId}/{memoId} - 메모 삭제 */
    @Operation(summary = "메모 삭제", description = "작성자만 삭제할 수 있으며 사진도 함께 삭제됩니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "메모 삭제 성공",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            examples = @ExampleObject(name = "success", value = """
                                    {
                                      "timeStamp": "2026-12-16 10:00:00",
                                      "status": 200,
                                      "message": "deleteMemo",
                                      "result": null,
                                      "success": true
                                    }
                                    """))),
            @ApiResponse(responseCode = "403", description = "[P002] 장소 접근 권한 없음 | [M002] 작성자가 아님"),
            @ApiResponse(responseCode = "404", description = "[P001] 식물 없음 | [M001] 메모 없음")
    })
    ResponseEntity<JsonResponse> deleteMemo(
            @Parameter(hidden = true) String nanoId,
            @Parameter(description = "식물 ID", example = "1") Long plantId,
            @Parameter(description = "메모 ID", example = "12") Long memoId
    );
}
