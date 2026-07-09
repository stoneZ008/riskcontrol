package com.riskcontrol.ruleengine.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VersionRepository extends JpaRepository<RuleVersionEntity, Long> {

    List<RuleVersionEntity> findByRuleIdOrderByVersionDesc(String ruleId);

    Optional<RuleVersionEntity> findByRuleIdAndVersion(String ruleId, int version);

    long countByRuleId(String ruleId);
}
