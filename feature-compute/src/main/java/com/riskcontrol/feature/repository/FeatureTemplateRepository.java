package com.riskcontrol.feature.repository;

import com.riskcontrol.feature.model.FeatureTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FeatureTemplateRepository extends JpaRepository<FeatureTemplate, Long> {
    Optional<FeatureTemplate> findByTemplateCode(String templateCode);
}
