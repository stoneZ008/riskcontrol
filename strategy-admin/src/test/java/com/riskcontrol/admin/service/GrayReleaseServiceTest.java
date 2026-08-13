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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("GrayReleaseService - 灰度发布")
class GrayReleaseServiceTest {

    @Autowired
    private GrayReleaseService grayReleaseService;
    @Autowired
    private GrayReleaseRepository grayReleaseRepository;
    @Autowired
    private StrategyRepository strategyRepository;
    @Autowired
    private StrategyNodeRepository nodeRepository;
    @Autowired
    private StrategyEdgeRepository edgeRepository;
    @Autowired
    private AuditLogRepository auditLogRepository;
    @Autowired
    private StrategyVersionRepository versionRepository;

    private String strategyId;

    @BeforeEach
    void cleanUp() {
        grayReleaseRepository.deleteAll();
        edgeRepository.deleteAll();
        nodeRepository.deleteAll();
        versionRepository.deleteAll();
        auditLogRepository.deleteAll();
        strategyRepository.deleteAll();

        strategyRepository.save(StrategyEntity.builder()
                .strategyId("STR_GRAY_001").name("Gray Test").scene("TRADE")
                .status(StrategyStatus.PUBLISHED).currentVersion(2)
                .createdBy("admin").updatedBy("admin")
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build());
        strategyId = "STR_GRAY_001";
    }

    @Nested
    @DisplayName("startGray() - 启动灰度")
    class StartGrayTest {

        @Test
        @DisplayName("启动灰度 - 状态RUNNING, 策略状态变GRAY")
        void testStartGray() {
            var result = grayReleaseService.startGray(strategyId, 2, 3, "PERCENTAGE", 10, null, "admin");

            assertNotNull(result.getGrayId());
            assertEquals(GrayStatus.RUNNING, result.getStatus());
            assertEquals(10, result.getGrayPercent());

            var strategy = strategyRepository.findByStrategyId(strategyId).orElseThrow();
            assertEquals(StrategyStatus.GRAY, strategy.getStatus());
        }

        @Test
        @DisplayName("策略不存在 - 抛异常")
        void testStrategyNotFound() {
            assertThrows(IllegalArgumentException.class,
                    () -> grayReleaseService.startGray("NON_EXIST", 1, 2, "PERCENTAGE", 10, null, "admin"));
        }
    }

    @Nested
    @DisplayName("adjustPercent() - 调整灰度比例")
    class AdjustTest {

        @Test
        @DisplayName("调整比例 - grayPercent更新")
        void testAdjustPercent() {
            var gray = grayReleaseService.startGray(strategyId, 2, 3, "PERCENTAGE", 10, null, "admin");

            var result = grayReleaseService.adjustPercent(gray.getGrayId(), 50);

            assertEquals(50, result.getGrayPercent());
        }
    }

    @Nested
    @DisplayName("completeGray() - 完成灰度")
    class CompleteTest {

        @Test
        @DisplayName("完成灰度 - 状态COMPLETED, 策略版本更新")
        void testCompleteGray() {
            var gray = grayReleaseService.startGray(strategyId, 2, 3, "PERCENTAGE", 100, null, "admin");

            grayReleaseService.completeGray(gray.getGrayId(), "admin");

            var completed = grayReleaseRepository.findByGrayId(gray.getGrayId()).orElseThrow();
            assertEquals(GrayStatus.COMPLETED, completed.getStatus());
            assertNotNull(completed.getCompletedAt());

            var strategy = strategyRepository.findByStrategyId(strategyId).orElseThrow();
            assertEquals(StrategyStatus.PUBLISHED, strategy.getStatus());
            assertEquals(3, strategy.getCurrentVersion());
        }
    }

    @Nested
    @DisplayName("rollbackGray() - 灰度回滚")
    class RollbackTest {

        @Test
        @DisplayName("灰度回滚 - 状态ROLLED_BACK, 策略版本回退")
        void testRollbackGray() {
            var gray = grayReleaseService.startGray(strategyId, 2, 3, "PERCENTAGE", 50, null, "admin");

            grayReleaseService.rollbackGray(gray.getGrayId(), "admin");

            var rolledBack = grayReleaseRepository.findByGrayId(gray.getGrayId()).orElseThrow();
            assertEquals(GrayStatus.ROLLED_BACK, rolledBack.getStatus());

            var strategy = strategyRepository.findByStrategyId(strategyId).orElseThrow();
            assertEquals(2, strategy.getCurrentVersion());
        }
    }

    @Nested
    @DisplayName("listByStrategy() - 灰度列表")
    class ListTest {

        @Test
        @DisplayName("查询策略关联的灰度记录")
        void testListByStrategy() {
            grayReleaseService.startGray(strategyId, 2, 3, "PERCENTAGE", 10, null, "admin");

            var list = grayReleaseService.listByStrategy(strategyId);

            assertEquals(1, list.size());
        }
    }
}
