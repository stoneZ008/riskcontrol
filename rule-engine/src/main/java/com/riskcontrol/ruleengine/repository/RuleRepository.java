package com.riskcontrol.ruleengine.repository;

import com.riskcontrol.ruleengine.model.RuleScene;
import com.riskcontrol.ruleengine.model.RuleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RuleRepository extends JpaRepository<RuleDefinitionEntity, Long> {

    Optional<RuleDefinitionEntity> findByRuleId(String ruleId);

    List<RuleDefinitionEntity> findBySceneAndStatus(RuleScene scene, RuleStatus status);

    List<RuleDefinitionEntity> findByStatus(RuleStatus status);

    @Query("SELECT r FROM RuleDefinitionEntity r WHERE r.scene = :scene AND r.status = :status ORDER BY r.priority ASC")
    List<RuleDefinitionEntity> findActiveRulesBySceneOrdered(@Param("scene") RuleScene scene, @Param("status") RuleStatus status);

    List<RuleDefinitionEntity> findByRuleSetId(String ruleSetId);

    List<RuleDefinitionEntity> findByRuleSetIdAndStatus(String ruleSetId, RuleStatus status);

    boolean existsByRuleId(String ruleId);
}
