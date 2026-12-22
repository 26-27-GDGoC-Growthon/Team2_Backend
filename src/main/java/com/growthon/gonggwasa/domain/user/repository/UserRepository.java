package com.growthon.gonggwasa.domain.user.repository;

import java.util.Optional;

import com.growthon.gonggwasa.domain.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
