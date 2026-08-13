package com.riskcontrol.ruleengine.repository;

import com.riskcontrol.ruleengine.model.RuleScene;
import com.riskcontrol.ruleengine.model.RuleSetStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RuleSetRepository extends JpaRepository<RuleSetEntity, Long> {

    Optional<RuleSetEntity> findByRuleSetId(String ruleSetId);

    List<RuleSetEntity> findByScene(RuleScene scene);

    List<RuleSetEntity> findByStatus(RuleSetStatus status);

    List<RuleSetEntity> findBySceneAndStatus(RuleScene scene, RuleSetStatus status);

    boolean existsByRuleSetId(String ruleSetId);
}
