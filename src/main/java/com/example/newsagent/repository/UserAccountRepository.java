package com.example.newsagent.repository;

import com.example.newsagent.entity.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByPhone(String phone);
    boolean existsByPhone(String phone);
    List<UserAccount> findAllByEnabledTrueOrderByIdAsc();
}
