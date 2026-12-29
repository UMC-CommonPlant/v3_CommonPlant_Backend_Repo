package com.commonplant.garden.friend.service;

import com.commonplant.garden.belong.entity.Belong;
import com.commonplant.garden.belong.entity.BelongRepository;
import com.commonplant.garden.common.exception.BusinessException;
import com.commonplant.garden.friend.dto.FriendDto;
import com.commonplant.garden.friend.entity.Friend;
import com.commonplant.garden.friend.entity.FriendRepository;
import com.commonplant.garden.friend.enums.FriendStatus;
import com.commonplant.garden.friend.exception.FriendErrorCode;
import com.commonplant.garden.place.entity.Place;
import com.commonplant.garden.place.service.PlaceServiceImpl;
import com.commonplant.garden.user.entity.User;
import com.commonplant.garden.user.service.UserServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@RequiredArgsConstructor
@Service
public class FriendServiceImpl implements FriendService {

    private final UserServiceImpl userService;
    private final PlaceServiceImpl placeService;
    private final FriendRepository friendRepository;
    private final BelongRepository belongRepository;

    @Transactional
    @Override
    public FriendDto.sendFriendRes sendFriendRequest(String nanoId, FriendDto.sendFriendReq req) {
        // 1. 빈 값 검증
        if (req.getPlaceCode() == null || req.getPlaceCode().isBlank()) {
            throw new BusinessException(FriendErrorCode.PLACE_CODE_REQUIRED);
        }
        List<String> receiverNanoIds = req.getReceiverNanoId();
        if (receiverNanoIds == null || receiverNanoIds.isEmpty()
                || receiverNanoIds.stream().anyMatch(id -> id == null || id.isBlank())) {
            throw new BusinessException(FriendErrorCode.RECEIVER_REQUIRED);
        }

        // 2. 보낸 사람이 해당 장소의 멤버인지 확인
        User sender = userService.findActiveUserByNanoId(nanoId);

        if (belongRepository.countUserOnPlace(sender.getNanoId(), req.getPlaceCode()) < 1) {
            throw new BusinessException(FriendErrorCode.SENDER_NOT_ON_PLACE);
        }

        // 3. 이하 기존 로직 (받는 사람 검증 -> 저장 -> 응답)
        for (String receiverNanoId : receiverNanoIds) {
            User receiver = userService.findActiveUserByNanoId(receiverNanoId);

            if (belongRepository.countUserOnPlace(receiver.getNanoId(), req.getPlaceCode()) > 0) {
                throw new BusinessException(FriendErrorCode.USER_ALREADY_ON_PLACE);
            }
        }

        for (String receiverNanoId : receiverNanoIds) {
            Friend friend = Friend.builder()
                    .sender(sender.getNanoId())
                    .receiver(receiverNanoId)
                    .placeCode(req.getPlaceCode())
                    .status(FriendStatus.PENDING)
                    .build();
            friendRepository.save(friend);
        }

        return new FriendDto.sendFriendRes(req.getPlaceCode(), receiverNanoIds);
    }

    @Transactional
    @Override
    public void acceptFriendRequest(String nanoId, FriendDto.friendDecisionReq req) {
        User receiver = userService.findActiveUserByNanoId(nanoId);

        Friend friend = friendRepository.findByFriendIdxAndReceiver(req.getFriendId(), receiver.getNanoId())
                .orElseThrow(() -> new BusinessException(FriendErrorCode.FRIEND_REQUEST_NOT_FOUND));

        friend.accept();

        Place place = placeService.getPlaceByCode(friend.getPlaceCode());

        if (belongRepository.countUserOnPlace(receiver.getNanoId(), place.getCode()) < 1) {
            belongRepository.save(Belong.builder().user(receiver).place(place).build());
        }
    }

    @Transactional
    @Override
    public void declineFriendRequest(String nanoId, FriendDto.friendDecisionReq req) {
        User receiver = userService.findActiveUserByNanoId(nanoId);

        Friend friend = friendRepository.findByFriendIdxAndReceiver(req.getFriendId(), receiver.getNanoId())
                .orElseThrow(() -> new BusinessException(FriendErrorCode.FRIEND_REQUEST_NOT_FOUND));

        friend.decline();
    }

    // 친구 요청 목록 조회
    @Transactional(readOnly = true)
    @Override
    public FriendDto.friendRequestListRes getFriendRequests(String nanoId) {
        User receiver = userService.findActiveUserByNanoId(nanoId);

        List<Friend> requests = friendRepository.findByReceiverAndStatus(receiver.getNanoId(), FriendStatus.PENDING);

        List<FriendDto.friendRequestItem> items = requests.stream().map(req -> {
            User sender = userService.findActiveUserByNanoId(req.getSender());

            Place place = placeService.getPlaceByCode(req.getPlaceCode());
            String placeName = placeService.getPlaceNameById(place.getPlaceIdx());
            String placeAddress = placeService.getPlaceAddressById(place.getPlaceIdx());

            return new FriendDto.friendRequestItem(
                    req.getFriendIdx(),
                    sender.getName(),
                    sender.getImgUrl(),
                    req.getPlaceCode(),
                    placeName,
                    placeAddress,
                    req.getStatus()
            );
        }).collect(Collectors.toList());

        return new FriendDto.friendRequestListRes(items);
    }

    @Transactional
    @Override
    public void deleteFriendRequest(String nanoId, Long friendId) {
        User receiver = userService.findActiveUserByNanoId(nanoId);

        // 본인이 받은 요청만 삭제 가능 (다른 사람의 요청 id를 넣으면 NOT_FOUND)
        Friend friend = friendRepository.findByFriendIdxAndReceiver(friendId, receiver.getNanoId())
                .orElseThrow(() -> new BusinessException(FriendErrorCode.FRIEND_REQUEST_NOT_FOUND));

        friendRepository.delete(friend);
    }

    // 회원 탈퇴 시 UserServiceImpl에서 호출: 보낸 요청과 받은 요청을 모두 삭제
    @Transactional
    @Override
    public void deleteAllFriendRequestsByNanoId(String nanoId) {
        friendRepository.deleteAllByNanoId(nanoId);
    }
}
