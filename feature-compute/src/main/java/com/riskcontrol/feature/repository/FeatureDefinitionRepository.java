package com.riskcontrol.feature.repository;

import com.riskcontrol.feature.model.FeatureDefinition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FeatureDefinitionRepository extends JpaRepository<FeatureDefinition, Long> {

    List<FeatureDefinition> findByEventTypeAndStatus(String eventType, Integer status);

    Optional<FeatureDefinition> findByFeatureCode(String featureCode);

    List<FeatureDefinition> findByStatus(Integer status);
}
