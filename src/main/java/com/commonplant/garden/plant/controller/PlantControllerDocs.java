package com.commonplant.garden.plant.controller;

import com.commonplant.garden.common.dto.JsonResponse;
import com.commonplant.garden.plant.dto.PlantRequest;
import com.commonplant.garden.plant.dto.PlantResponse;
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
import jakarta.servlet.http.Part;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "Plant", description = "식물 생성/조회/수정/삭제 API")
@SecurityRequirement(name = "bearerAuth")
public interface PlantControllerDocs {

    /* DELETE /plants/{plantId} - 식물 삭제 */
    @Operation(summary = "식물 삭제", description = "장소에 속한 식물을 삭제합니다. 식물 사진과 메모(사진 포함)도 함께 삭제됩니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "식물 삭제 성공",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = PlantResponse.DeleteJsonResponse.class),
                            examples = @ExampleObject(name = "success", summary = "식물 삭제 성공 응답", value = """
                                    {
                                      "timeStamp": "2026-05-12 19:30:00",
                                      "status": 200,
                                      "message": "deletePlant",
                                      "result": {
                                        "plantId": 1
                                      },
                                      "success": true
                                    }
                                    """))),
            @ApiResponse(responseCode = "403", description = "[P103] 장소 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "[P101] 장소 없음 | [P001] 식물 없음")
    })
    ResponseEntity<JsonResponse> deletePlant(
            @Parameter(hidden = true) String nanoId,
            @Parameter(description = "식물 ID", example = "1") Long plantId,
            @Parameter(description = "식물이 속한 장소 코드", example = "Abc123") String placeCode
    );

    // ──────────────────────────────────────────────────────────────────────────
    /* GET /plants/{plantId}/edit - 식물 수정 정보 조회 */
    @Operation(summary = "식물 수정 정보 조회", description = "식물 수정 화면에 필요한 현재 이미지, 애칭, 마지막 물 준 날짜를 조회합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "식물 수정 정보 조회 성공",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = PlantResponse.EditInfoJsonResponse.class),
                            examples = @ExampleObject(name = "success", summary = "식물 수정 정보 조회 성공 응답", value = """
                                    {
                                      "timeStamp": "2026-05-12 19:30:00",
                                      "status": 200,
                                      "message": "getPlantEditInfo",
                                      "result": {
                                        "imageKey": "images/places/Abc123/plants/1/monstera.png",
                                        "imageUrl": "https://garage.example.com/images/places/Abc123/plants/1/monstera.png",
                                        "nickname": "거실 몬스테라",
                                        "lastWateredDate": "2026-05-12"
                                      },
                                      "success": true
                                    }
                                    """))),
            @ApiResponse(responseCode = "403", description = "[P002] 장소 접근 권한 없음"),
            @ApiResponse(responseCode = "404", description = "[P001] 식물 없음")
    })
    ResponseEntity<JsonResponse> getPlantEditInfo(
            @Parameter(hidden = true) String nanoId,
            @Parameter(description = "식물 ID", example = "1") Long plantId
    );

    // ──────────────────────────────────────────────────────────────────────────
    /* PUT /plants/{plantId} - 식물 수정 */
    @Operation(summary = "식물 수정", description = """
            애칭과 마지막 물 준 날짜는 전달된 값만 수정합니다.
            - 사진 유지: plant.imageKey 에 기존 key 를 보냅니다. **보내지 않으면 사진이 삭제됩니다.**
            - 사진 교체·추가: image 파트에 새 파일을 보냅니다.
            - 사진 삭제: image 파트 없이 plant.imageKey 를 null 로 보냅니다.
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "식물 수정 성공",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = PlantResponse.EditInfoJsonResponse.class),
                            examples = @ExampleObject(name = "success", summary = "식물 수정 성공 응답", value = """
                                    {
                                      "timeStamp": "2026-05-12 19:30:00",
                                      "status": 200,
                                      "message": "updatePlant",
                                      "result": {
                                        "imageKey": "images/places/Abc123/plants/1/monstera-updated.png",
                                        "imageUrl": "https://garage.example.com/images/places/Abc123/plants/1/monstera-updated.png",
                                        "nickname": "새 몬스테라",
                                        "lastWateredDate": "2026-05-13"
                                      },
                                      "success": true
                                    }
                                    """))),
            @ApiResponse(responseCode = "400", description = "[P003] 수정할 값 없음 | [P004] 애칭 오류 | [P005] 기존과 다른 imageKey | [P006], [P007] plant 파트 형식 오류 | [P008] 값 검증 실패 | [S001] 이미지 형식 오류"),
            @ApiResponse(responseCode = "413", description = "[C011] 업로드 용량 초과 (이미지 10MB)"),
            @ApiResponse(responseCode = "403", description = "[P103] 장소 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "[P101] 장소 없음 | [P001] 식물 없음")
    })
    @RequestBody(
            description = "식물 수정 multipart 요청",
            content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                    schema = @Schema(implementation = PlantRequest.UpdateMultipartRequest.class),
                    encoding = {
                            @Encoding(name = "plant", contentType = MediaType.APPLICATION_JSON_VALUE),
                            @Encoding(name = "image", contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE)
                    })
    )
    ResponseEntity<JsonResponse> updatePlant(
            @Parameter(hidden = true) String nanoId,
            @Parameter(description = "식물 ID", example = "1") Long plantId,
            @Parameter(description = "식물이 속한 장소 코드", example = "Abc123") String placeCode,
            @Parameter(
                    description = "식물 수정 정보(JSON)",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = PlantRequest.UpdateRequest.class),
                            examples = @ExampleObject(value = """
                                    {
                                      "imageKey": "images/places/Abc123/plants/1/monstera.png",
                                      "nickname": "새 몬스테라",
                                      "lastWateredDate": "2026-05-13"
                                    }
                                    """))
            ) Part plant,
            @Parameter(
                    description = "식물 이미지 파일(선택)",
                    content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                            schema = @Schema(type = "string", format = "binary"))
            ) MultipartFile image
    );

    // ──────────────────────────────────────────────────────────────────────────
    /* GET /plants/{plantId} - 식물 상세 조회 */
    @Operation(summary = "식물 상세 조회", description = "식물 상세 정보와 장소명을 조회합니다. memo 는 항상 null 이며, 메모는 GET /memo/{plantId} 로 조회합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "식물 상세 조회 성공",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = PlantResponse.DetailJsonResponse.class),
                            examples = @ExampleObject(name = "success", summary = "식물 상세 조회 성공 응답", value = """
                                    {
                                      "timeStamp": "2026-05-12 19:30:00",
                                      "status": 200,
                                      "message": "getPlant",
                                      "result": {
                                        "plantId": 1,
                                        "scientificNameKo": "몬스테라",
                                        "scientificNameEn": "Monstera deliciosa",
                                        "registeredAt": "2026-05-12T19:30:00",
                                        "lastWateredDate": "2026-05-12",
                                        "imageUrl": "https://garage.example.com/images/places/Abc123/plants/1/monstera.png",
                                        "memo": null,
                                        "placeName": "거실 정원",
                                        "plantInfo": "햇빛이 잘 드는 거실에서 키우는 몬스테라입니다."
                                      },
                                      "success": true
                                    }
                                    """))),
            @ApiResponse(responseCode = "403", description = "[P002] 장소 접근 권한 없음"),
            @ApiResponse(responseCode = "404", description = "[P001] 식물 없음")
    })
    ResponseEntity<JsonResponse> getPlant(
            @Parameter(hidden = true) String nanoId,
            @Parameter(description = "식물 ID", example = "1") Long plantId
    );

    // ──────────────────────────────────────────────────────────────────────────
    /* GET /plants - 내 식물 목록 조회 */
    @Operation(summary = "내 식물 목록 조회", description = "사용자가 속한 모든 장소의 식물을 페이지 단위로 조회합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "식물 목록 조회 성공",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = PlantResponse.PlantListJsonResponse.class),
                            examples = @ExampleObject(name = "success", summary = "식물 목록 조회 성공 응답", value = """
                                    {
                                      "timeStamp": "2026-05-12 19:30:00",
                                      "status": 200,
                                      "message": "getPlants",
                                      "result": {
                                        "content": {
                                          "items": [
                                            {
                                              "plantId": 1,
                                              "nickname": "거실 몬스테라",
                                              "representativeImageUrl": "https://garage.example.com/images/places/Abc123/plants/1/monstera.png"
                                            }
                                          ],
                                          "totalCount": 42,
                                          "page": 0,
                                          "size": 20
                                        }
                                      },
                                      "success": true
                                    }
                                    """)))
    })
    ResponseEntity<JsonResponse> getPlants(
            @Parameter(hidden = true) String nanoId,
            @Parameter(description = "페이지 번호(0부터 시작)", example = "0") int page,
            @Parameter(description = "페이지 크기(최대 50)", example = "20") int size
    );

    // ──────────────────────────────────────────────────────────────────────────
    /* POST /plants - 식물 생성 */
    @Operation(summary = "식물 생성", description = "접근 가능한 장소에 새 식물을 등록합니다. plant는 JSON, image는 선택 업로드입니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "식물 생성 성공",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = PlantResponse.CreateJsonResponse.class),
                            examples = @ExampleObject(name = "success", summary = "식물 생성 성공 응답", value = """
                                    {
                                      "timeStamp": "2026-05-12 19:30:00",
                                      "status": 201,
                                      "message": "createPlant",
                                      "result": {
                                        "plantId": 1
                                      },
                                      "success": true
                                    }
                                    """))),
            @ApiResponse(responseCode = "400", description = "[P006], [P007] plant 파트 형식 오류 | [P008] 값 검증 실패 | [S001] 이미지 형식 오류"),
            @ApiResponse(responseCode = "413", description = "[C011] 업로드 용량 초과 (이미지 10MB)"),
            @ApiResponse(responseCode = "403", description = "[P103] 장소 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "[P101] 장소 없음")
    })
    @RequestBody(
            description = "식물 생성 multipart 요청",
            required = true,
            content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                    schema = @Schema(implementation = PlantRequest.CreateMultipartRequest.class),
                    encoding = {
                            @Encoding(name = "plant", contentType = MediaType.APPLICATION_JSON_VALUE),
                            @Encoding(name = "image", contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE)
                    })
    )
    ResponseEntity<JsonResponse> createPlant(
            @Parameter(hidden = true) String nanoId,
            @Parameter(
                    description = "식물 생성 정보(JSON)",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = PlantRequest.CreateRequest.class),
                            examples = @ExampleObject(value = """
                                    {
                                      "placeCode": "Abc123",
                                      "scientificNameKo": "몬스테라",
                                      "scientificNameEn": "Monstera deliciosa",
                                      "nickname": "거실 몬스테라",
                                      "lastWateredDate": "2026-05-12",
                                      "description": "햇빛이 잘 드는 거실에서 키우는 몬스테라입니다."
                                    }
                                    """))
            ) Part plant,
            @Parameter(
                    description = "식물 이미지 파일(선택)",
                    content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                            schema = @Schema(type = "string", format = "binary"))
            ) MultipartFile image
    );
}
