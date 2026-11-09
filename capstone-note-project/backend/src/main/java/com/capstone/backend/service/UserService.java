package com.capstone.backend.service;

import com.capstone.backend.dto.SignUpRequestDto;
import com.capstone.backend.dto.UserProfileResponseDto;
import com.capstone.backend.entity.Friend;
import com.capstone.backend.entity.FriendStatus;
import com.capstone.backend.entity.User;
import com.capstone.backend.repository.FriendRepository;
import com.capstone.backend.repository.NoteRepository;
import com.capstone.backend.repository.UserRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final FriendRepository friendRepository;
    private final NoteRepository noteRepository;
    private final PasswordEncoder passwordEncoder;

    public void create(@Valid SignUpRequestDto signUpRequestDto) {

        if (!signUpRequestDto.getPassword()
                .equals(signUpRequestDto.getPasswordConfirm())) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
        }

        if(userRepository.existsByEmail(signUpRequestDto.getEmail())) {
            throw new IllegalArgumentException("이미 사용 중인 이메일입니다.");
        }

        User user = User.builder()
                .email(signUpRequestDto.getEmail())
                .password(passwordEncoder.encode(signUpRequestDto.getPassword()))
                .nickname(signUpRequestDto.getNickname())
                .phone(signUpRequestDto.getPhone())
                .build();

        userRepository.save(user);
    }

    public boolean isNicknameDuplicate(String nickname) {
        return userRepository.existsByNickname(nickname);
    }

    public String findEmailByNicknameAndPhone(String nickname, String phone) {
        User user = userRepository
                .findByNicknameAndPhone(nickname, phone)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "일치하는 회원 정보를 찾을 수 없습니다."
                        )
                );

        return user.getEmail();
    }

    public User findByNicknameAndEmail(String nickname, String email) {
        User user = userRepository
                .findByNicknameAndEmail(nickname, email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "일치하는 회원 정보를 찾을 수 없습니다."
                        )
                );

        return user;
    }

    public void resetPassword(String email, String newPassword, String confirmPassword) {
        if (!newPassword.equals(confirmPassword)) {
            throw new IllegalArgumentException(
                    "비밀번호가 일치하지 않습니다."
            );
        }

        User user = userRepository
                .findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "사용자를 찾을 수 없습니다."
                        )
                );
        
        // 기존 비밀번호와 동일한지 확인
        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new IllegalArgumentException(
                    "현재 사용 중인 비밀번호와 동일한 비밀번호는 사용할 수 없습니다."
            );
        }

        user.setPassword(
                passwordEncoder.encode(newPassword)
        );

        userRepository.save(user);
    }

    public User login(String email, String password) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "이메일 또는 비밀번호가 일치하지 않습니다."
                        )
                );

        if (!passwordEncoder.matches(
                password,
                user.getPassword()
        )) {
            throw new IllegalArgumentException(
                    "이메일 또는 비밀번호가 일치하지 않습니다."
            );
        }

        return user;
    }

    public User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "사용자를 찾을 수 없습니다."
                        )
                );
    }
    
    // 프로필 조회
    public UserProfileResponseDto getUserProfile(Long loginUserId, Long targetUserId) {

        // 본인 프로필 조회 차단
        if (loginUserId.equals(targetUserId)) {
            throw new IllegalArgumentException(
                    "본인의 프로필은 이 경로로 조회할 수 없습니다."
            );
        }

        // 현재 로그인 사용자와 조회 대상 사용자의 친구 관계 확인
        Friend friend = friendRepository.findRelationBetweenUsers(loginUserId, targetUserId)
                                        .orElseThrow(() -> new IllegalArgumentException(
                                                "친구만 프로필을 조회할 수 있습니다."
                                        )
                                    );

        // 친구 요청 승인까지 완료된 관계인지 확인
        if (friend.getStatus() != FriendStatus.ACCEPTED) {
            throw new IllegalArgumentException(
                    "친구만 프로필을 조회할 수 있습니다."
            );
        }

        // 조회 대상 사용자 정보 가져오기
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "사용자를 찾을 수 없습니다."
                        )
                );

        // 조회 대상 사용자의 친구 수
        long friendCount =
                friendRepository.countFriendsByUserIdAndStatus(
                        targetUserId,
                        FriendStatus.ACCEPTED
                );

        // 조회 대상 사용자의 저장된 노트 수
        long noteCount =
                noteRepository.countByUser_IdAndDeletedFalse(targetUserId);

        return new UserProfileResponseDto(
                user.getId(),
                user.getNickname(),
                user.getEmail(),
                friendCount,
                noteCount
        );
    }
}
