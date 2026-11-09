package com.capstone.backend.repository;

import com.capstone.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);
    Optional<User> findByNickname(String nickname);
    boolean existsByEmail(String email);
    boolean existsByNickname(String nickname);

    Optional<User> findByNicknameAndPhone(String nickname, String phone);
    Optional<User> findByNicknameAndEmail(String nickname, String email);

    List<User> findByNicknameContainingIgnoreCaseOrEmailContainingIgnoreCase(
            String nickname,
            String email
    );
}
