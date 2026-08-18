package com.example.newsagent.repository;

import com.example.newsagent.entity.Preference;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PreferenceRepository extends JpaRepository<Preference, Long> {
    Optional<Preference> findByUserIdAndKeywordIgnoreCase(Long userId, String keyword);
    List<Preference> findAllByUserIdAndBlockedTrueOrderByLastUpdatedDesc(Long userId);
    void deleteAllByUserId(Long userId);
}
