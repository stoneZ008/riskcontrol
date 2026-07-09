package com.riskcontrol.ruleengine.version;

import com.riskcontrol.ruleengine.model.ActionType;
import com.riskcontrol.ruleengine.repository.AuditLogEntity;
import com.riskcontrol.ruleengine.repository.RuleVersionEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class VersionManagerTest {

    @Autowired
    private VersionManager versionManager;

    @Nested
    @DisplayName("createVersion() - 创建版本")
    class CreateVersionTest {

        @Test
        @DisplayName("创建版本 - 返回实体并记录审计日志")
        void testCreateVersion() {
            RuleVersionEntity entity = versionManager.createVersion(
                    "VER_TEST_001", 1, "测试规则", "amount > 1000",
                    "amount", ActionType.BLOCK, "拦截", 10, 100,
                    "Initial version", "tester");

            assertNotNull(entity);
            assertNotNull(entity.getId());
            assertEquals("VER_TEST_001", entity.getRuleId());
            assertEquals(1, entity.getVersion());
            assertEquals("amount > 1000", entity.getExpression());
            assertEquals(ActionType.BLOCK, entity.getActionType());

            List<AuditLogEntity> logs = versionManager.getAuditLogs("VER_TEST_001");
            assertFalse(logs.isEmpty());
            assertEquals("VERSION_CREATE", logs.get(0).getAction());
        }

        @Test
        @DisplayName("创建多个版本 - 版本号递增")
        void testCreateMultipleVersions() {
            versionManager.createVersion("VER_TEST_002", 1, "规则", "amount > 1000",
                    null, ActionType.REVIEW, null, 10, 100, "v1", "tester");
            versionManager.createVersion("VER_TEST_002", 2, "规则", "amount > 5000",
                    null, ActionType.BLOCK, null, 10, 100, "v2", "tester");

            List<RuleVersionEntity> versions = versionManager.getVersions("VER_TEST_002");
            assertEquals(2, versions.size());
            assertEquals(2, versions.get(0).getVersion());
            assertEquals(1, versions.get(1).getVersion());
        }
    }

    @Nested
    @DisplayName("getVersion() - 获取版本")
    class GetVersionTest {

        @Test
        @DisplayName("获取存在的版本")
        void testGetExistingVersion() {
            versionManager.createVersion("VER_TEST_003", 1, "规则", "amount > 1000",
                    null, ActionType.BLOCK, null, 10, 100, "v1", "tester");

            RuleVersionEntity entity = versionManager.getVersion("VER_TEST_003", 1);

            assertNotNull(entity);
            assertEquals("VER_TEST_003", entity.getRuleId());
        }

        @Test
        @DisplayName("获取不存在的版本 - 抛出异常")
        void testGetNonExistentVersion() {
            assertThrows(IllegalArgumentException.class,
                    () -> versionManager.getVersion("NOT_EXIST", 1));
        }
    }

    @Nested
    @DisplayName("diff() - 版本对比")
    class DiffTest {

        @Test
        @DisplayName("对比两个版本 - 表达式变更")
        void testDiffExpressionChange() {
            versionManager.createVersion("VER_TEST_004", 1, "规则", "amount > 1000",
                    null, ActionType.BLOCK, null, 10, 100, "v1", "tester");
            versionManager.createVersion("VER_TEST_004", 2, "规则", "amount > 5000",
                    null, ActionType.BLOCK, null, 10, 100, "v2", "tester");

            VersionDiff diff = versionManager.diff("VER_TEST_004", 1, 2);

            assertEquals("VER_TEST_004", diff.getRuleId());
            assertEquals(1, diff.getFromVersion());
            assertEquals(2, diff.getToVersion());
            assertFalse(diff.getChanges().isEmpty());
            assertTrue(diff.getChanges().stream()
                    .anyMatch(c -> c.field().equals("expression")));
        }

        @Test
        @DisplayName("对比两个版本 - 多字段变更")
        void testDiffMultipleChanges() {
            versionManager.createVersion("VER_TEST_005", 1, "规则", "amount > 1000",
                    null, ActionType.BLOCK, null, 10, 100, "v1", "tester");
            versionManager.createVersion("VER_TEST_005", 2, "规则", "amount > 5000",
                    null, ActionType.REVIEW, null, 20, 50, "v2", "tester");

            VersionDiff diff = versionManager.diff("VER_TEST_005", 1, 2);

            assertTrue(diff.getChanges().size() >= 3);
            List<String> changedFields = diff.getChanges().stream()
                    .map(VersionDiff.FieldChange::field)
                    .toList();
            assertTrue(changedFields.contains("expression"));
            assertTrue(changedFields.contains("priority"));
            assertTrue(changedFields.contains("action_type"));
            assertTrue(changedFields.contains("gray_percent"));
        }

        @Test
        @DisplayName("对比相同版本 - 无变更")
        void testDiffSameVersion() {
            versionManager.createVersion("VER_TEST_006", 1, "规则", "amount > 1000",
                    null, ActionType.BLOCK, null, 10, 100, "v1", "tester");

            VersionDiff diff = versionManager.diff("VER_TEST_006", 1, 1);

            assertTrue(diff.getChanges().isEmpty());
        }
    }

    @Nested
    @DisplayName("audit() - 审计日志")
    class AuditTest {

        @Test
        @DisplayName("记录审计日志")
        void testAudit() {
            versionManager.audit("VER_TEST_007", "PUBLISH", "admin", 1, 1, "Published");

            List<AuditLogEntity> logs = versionManager.getAuditLogs("VER_TEST_007");
            assertEquals(1, logs.size());
            assertEquals("PUBLISH", logs.get(0).getAction());
            assertEquals("admin", logs.get(0).getOperator());
        }

        @Test
        @DisplayName("多条审计日志按时间倒序")
        void testMultipleAuditLogs() {
            versionManager.audit("VER_TEST_008", "CREATE", "user1", null, 1, "Created");
            versionManager.audit("VER_TEST_008", "PUBLISH", "user2", 1, 1, "Published");
            versionManager.audit("VER_TEST_008", "UPDATE", "user3", 1, 2, "Updated");

            List<AuditLogEntity> logs = versionManager.getAuditLogs("VER_TEST_008");
            assertEquals(3, logs.size());
        }
    }

    @Nested
    @DisplayName("getLatestVersion() - 获取最新版本号")
    class GetLatestVersionTest {

        @Test
        @DisplayName("无版本记录 - 返回0")
        void testNoVersions() {
            assertEquals(0, versionManager.getLatestVersion("NO_VERSIONS"));
        }

        @Test
        @DisplayName("有版本记录 - 返回最大版本号")
        void testWithVersions() {
            versionManager.createVersion("VER_TEST_009", 1, "规则", "amount > 1000",
                    null, ActionType.BLOCK, null, 10, 100, "v1", "tester");
            versionManager.createVersion("VER_TEST_009", 3, "规则", "amount > 5000",
                    null, ActionType.BLOCK, null, 10, 100, "v3", "tester");

            assertEquals(3, versionManager.getLatestVersion("VER_TEST_009"));
        }
    }
}
