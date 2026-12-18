package com.commonplant.garden.user.service;

import com.commonplant.garden.user.dto.UserRequest;
import com.commonplant.garden.user.dto.UserResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface UserService {

    UserResponse getUserByNanoId(String nanoId);

    /** 다른 사용자 검색 (최대 50명, 이메일 등 비공개 정보 제외) */
    List<UserResponse.SearchResponse> searchUserByName(String keyword);

    /** 프로필 수정. 보내지 않은 값과 이미지는 그대로 유지한다. */
    UserResponse updateUser(String nanoId, UserRequest.UpdateRequest request, MultipartFile image);

    /** 사용자 행과 프로필 이미지 삭제. 탈퇴 전체 흐름은 UserWithdrawalFacade 에서 처리한다. */
    void deleteUser(String username);

    // ── helper ──────────────────────────────────────────────────────

    /** 이름으로 활성 사용자 조회. Friend 도메인에서 사용한다. */
    List<UserResponse> searchActiveUsersByUsername(String keyword);

}
