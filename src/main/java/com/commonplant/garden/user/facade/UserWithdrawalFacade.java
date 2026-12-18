package com.commonplant.garden.user.facade;

import com.commonplant.garden.auth.service.social.SocialUnlinkService;
import com.commonplant.garden.memo.service.MemoCleaner;
import com.commonplant.garden.place.service.PlaceService;
import com.commonplant.garden.user.entity.User;
import com.commonplant.garden.user.service.UserServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 회원 탈퇴(hard delete) 흐름
 *  1. 소유권 체크 및 장소 처리 / 2. 장소 멤버(Belong) 삭제 → PlaceService.leaveAllPlace
 *     (방장이면 가장 먼저 참여한 멤버에게 위임, 남은 멤버가 없으면 장소 삭제)
 *  3. 작성한 메모와 사진 삭제
 *  4. 사용자 삭제 (프로필 이미지 포함)
 *  ── 여기까지 하나의 트랜잭션 ──
 *  5. 커밋 이후 소셜 연동 해제
 *
 * 소셜 연동 해제는 되돌릴 수 없으므로 DB 삭제가 확정된 뒤에만 호출한다.
 *
 * PlaceServiceImpl 이 UserServiceImpl 을 주입받으므로, 순환 참조를 피하려고
 * UserService 가 아닌 별도 Facade 에서 흐름을 조합한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserWithdrawalFacade {

    private final UserServiceImpl userService;
    private final PlaceService placeService;
    private final MemoCleaner memoCleaner;
    private final SocialUnlinkService socialUnlinkService;
    private final TransactionTemplate transactionTemplate;

    public void withdraw(String nanoId) {
        User user = transactionTemplate.execute(status -> {
            User target = userService.findActiveUserByNanoId(nanoId);
            placeService.leaveAllPlace(nanoId);
            memoCleaner.deleteAllByWriter(nanoId);
            userService.deleteUser(nanoId);
            return target;
        });
        log.info("user withdrawn: nanoId={}", nanoId);

        socialUnlinkService.unlink(user.getProvider(), user.getProviderId());
    }
}
