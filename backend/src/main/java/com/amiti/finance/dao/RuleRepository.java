package com.amiti.finance.dao;

import com.amiti.finance.entity.Rule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RuleRepository extends JpaRepository<Rule, UUID> {
    List<Rule> findAllByUserIdOrderByPriorityAscCreatedAtAsc(UUID userId);

    List<Rule> findAllByUserIdAndActiveTrueOrderByPriorityAscCreatedAtAsc(UUID userId);

    Optional<Rule> findByIdAndUserId(UUID id, UUID userId);
}
