package com.riskcontrol.admin.service;

import com.riskcontrol.admin.model.*;
import com.riskcontrol.admin.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("ExperimentService - A/B 实验")
class ExperimentServiceTest {

    @Autowired
    private ExperimentService experimentService;
    @Autowired
    private ExperimentRepository experimentRepository;
    @Autowired
    private ExperimentVariantRepository variantRepository;
    @Autowired
    private ExperimentMetricRepository metricRepository;
    @Autowired
    private StrategyRepository strategyRepository;

    @BeforeEach
    void cleanUp() {
        metricRepository.deleteAll();
        variantRepository.deleteAll();
        experimentRepository.deleteAll();
        strategyRepository.deleteAll();

        strategyRepository.save(StrategyEntity.builder()
                .strategyId("STR_EXP_001").name("Exp Test").scene("TRADE")
                .status(StrategyStatus.PUBLISHED).currentVersion(2)
                .createdBy("admin").updatedBy("admin")
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build());
    }

    private Experiment buildExperiment(String expId) {
        return Experiment.builder()
                .experimentId(expId).name("Test Experiment")
                .strategyId("STR_EXP_001").trafficPercentage(20)
                .description("test experiment")
                .variants(List.of(
                        ExperimentVariant.builder().name("control").strategyVersion(1).trafficSplit(50).isControl(true).build(),
                        ExperimentVariant.builder().name("variant_a").strategyVersion(2).trafficSplit(50).isControl(false).build()
                ))
                .build();
    }

    @Nested
    @DisplayName("createExperiment() - 创建实验")
    class CreateTest {

        @Test
        @DisplayName("创建实验(含变体) - 正确持久化")
        void testCreateExperiment() {
            var result = experimentService.createExperiment(buildExperiment("EXP_001"), "admin");

            assertEquals("EXP_001", result.getExperimentId());
            assertEquals(ExperimentStatus.DRAFT, result.getStatus());
            assertNotNull(result.getVariants());
            assertEquals(2, result.getVariants().size());
        }

        @Test
        @DisplayName("创建实验 - 流量分配不等于100 抛异常")
        void testInvalidTrafficSplit() {
            var exp = Experiment.builder()
                    .experimentId("EXP_BAD").name("Bad").strategyId("STR_EXP_001")
                    .trafficPercentage(20)
                    .variants(List.of(
                            ExperimentVariant.builder().name("a").strategyVersion(1).trafficSplit(30).build(),
                            ExperimentVariant.builder().name("b").strategyVersion(2).trafficSplit(40).build()
                    ))
                    .build();

            assertThrows(IllegalArgumentException.class,
                    () -> experimentService.createExperiment(exp, "admin"));
        }

        @Test
        @DisplayName("创建重复experimentId - 抛异常")
        void testDuplicateId() {
            experimentService.createExperiment(buildExperiment("EXP_DUP"), "admin");

            assertThrows(IllegalArgumentException.class,
                    () -> experimentService.createExperiment(buildExperiment("EXP_DUP"), "admin"));
        }
    }

    @Nested
    @DisplayName("getExperiment() - 获取实验")
    class GetTest {

        @Test
        @DisplayName("获取实验 - 返回含变体")
        void testGetExperiment() {
            experimentService.createExperiment(buildExperiment("EXP_GET"), "admin");

            var result = experimentService.getExperiment("EXP_GET");

            assertEquals("EXP_GET", result.getExperimentId());
            assertEquals(2, result.getVariants().size());
        }

        @Test
        @DisplayName("获取不存在的实验 - 抛异常")
        void testGetNotFound() {
            assertThrows(IllegalArgumentException.class,
                    () -> experimentService.getExperiment("NON_EXIST"));
        }
    }

    @Nested
    @DisplayName("生命周期管理")
    class LifecycleTest {

        @Test
        @DisplayName("启动实验 - 状态RUNNING")
        void testStartExperiment() {
            experimentService.createExperiment(buildExperiment("EXP_START"), "admin");

            experimentService.startExperiment("EXP_START", "admin");

            var exp = experimentService.getExperiment("EXP_START");
            assertEquals(ExperimentStatus.RUNNING, exp.getStatus());
            assertNotNull(exp.getStartTime());
        }

        @Test
        @DisplayName("暂停实验 - 状态PAUSED")
        void testPauseExperiment() {
            experimentService.createExperiment(buildExperiment("EXP_PAUSE"), "admin");
            experimentService.startExperiment("EXP_PAUSE", "admin");

            experimentService.pauseExperiment("EXP_PAUSE", "admin");

            assertEquals(ExperimentStatus.PAUSED, experimentService.getExperiment("EXP_PAUSE").getStatus());
        }

        @Test
        @DisplayName("完成实验 - 状态COMPLETED")
        void testCompleteExperiment() {
            experimentService.createExperiment(buildExperiment("EXP_COMP"), "admin");
            experimentService.startExperiment("EXP_COMP", "admin");

            experimentService.completeExperiment("EXP_COMP", "admin");

            var exp = experimentService.getExperiment("EXP_COMP");
            assertEquals(ExperimentStatus.COMPLETED, exp.getStatus());
            assertNotNull(exp.getEndTime());
        }
    }

    @Nested
    @DisplayName("generateReport() - 实验报告")
    class ReportTest {

        @Test
        @DisplayName("生成报告 - 返回变体指标")
        void testGenerateReport() {
            experimentService.createExperiment(buildExperiment("EXP_RPT"), "admin");

            var report = experimentService.generateReport("EXP_RPT");

            assertEquals("EXP_RPT", report.getExperimentId());
            assertEquals(2, report.getVariants().size());
        }
    }

    @Nested
    @DisplayName("listExperiments() - 列表查询")
    class ListTest {

        @Test
        @DisplayName("列出所有实验")
        void testListAll() {
            experimentService.createExperiment(buildExperiment("EXP_L1"), "admin");
            experimentService.createExperiment(buildExperiment("EXP_L2"), "admin");

            var list = experimentService.listExperiments();

            assertTrue(list.size() >= 2);
        }

        @Test
        @DisplayName("按策略筛选")
        void testListByStrategy() {
            experimentService.createExperiment(buildExperiment("EXP_LS"), "admin");

            var list = experimentService.listByStrategy("STR_EXP_001");

            assertFalse(list.isEmpty());
        }
    }
}
