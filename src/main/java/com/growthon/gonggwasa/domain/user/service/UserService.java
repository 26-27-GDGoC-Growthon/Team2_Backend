package com.growthon.gonggwasa.domain.user.service;

import com.growthon.gonggwasa.domain.user.dto.UpdateNicknameRequest;
import com.growthon.gonggwasa.domain.user.dto.UserResponse;
import com.growthon.gonggwasa.domain.user.entity.User;
import com.growthon.gonggwasa.domain.user.repository.UserRepository;
import com.growthon.gonggwasa.global.exception.CustomException;
import com.growthon.gonggwasa.global.exception.code.CommonErrorCode;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {
    private final UserRepository userRepository;

    public UserResponse getMe(Long userId) {
        return UserResponse.from(findUser(userId));
    }

    @Transactional
    public UserResponse updateNickname(Long userId, UpdateNicknameRequest request) {
        User user = findUser(userId);
        user.changeNickname(request.nickname(), Instant.now());
        return UserResponse.from(user);
    }

    @Transactional
    public void delete(Long userId) {
        userRepository.delete(findUser(userId));
    }

    // 토큰은 유효한데 사용자가 없으면(탈퇴 등) 인증이 필요한 상태로 본다.
    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(CommonErrorCode.UNAUTHORIZED));
    }
}
