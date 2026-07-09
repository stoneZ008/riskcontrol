# 电商风控规则引擎 - 工程目录结构解析

> **项目名称:** rule-engine  
> **版本:** 1.0.0  
> **描述:** 电商风控规则引擎 - 基于 Aviator + DAG 决策树  
> **技术栈:** Spring Boot 3.2.5 / Java 21 / Aviator 5.4.3 / Spring Data JPA / H2 / Caffeine / Lombok

---

## 一、目录总览

```
rule-engine/
├── pom.xml                          # Maven 构建配置
├── PROJECT_STRUCTURE.md             # 本文档
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/riskcontrol/ruleengine/
│   │   │       ├── RuleEngineApplication.java        # Spring Boot 启动入口
│   │   │       ├── common/                           # 公共模块（统一响应、全局异常）
│   │   │       ├── compiler/                         # 规则编译模块（校验、冲突检测、编译缓存）
│   │   │       ├── config/                           # 配置模块（Aviator 配置入口）
│   │   │       ├── controller/                       # REST API 控制层
│   │   │       ├── dag/                              # DAG 决策树模块（规则路由与剪枝）
│   │   │       ├── executor/                         # 规则执行器模块
│   │   │       ├── function/                         # Aviator 自定义函数库
│   │   │       ├── hotreload/                        # 热更新模块（配置中心 + 内存决策树管理）
│   │   │       ├── model/                            # 领域模型与枚举
│   │   │       ├── repository/                       # JPA 持久化层（Entity + Repository）
│   │   │       ├── sandbox/                          # 规则执行沙箱（安全隔离）
│   │   │       ├── service/                          # 核心业务服务层
│   │   │       ├── template/                         # 规则模板模块
│   │   │       └── version/                          # 版本管理与灰度发布模块
│   │   └── resources/
│   │       ├── application.yml                       # 应用配置
│   │       ├── schema.sql                            # 数据库表结构定义
│   │       └── data.sql                              # 初始化种子数据
│   └── test/
│       └── java/
│           └── com/riskcontrol/ruleengine/
│               ├── RuleServiceTest.java              # 规则服务集成测试
│               └── sandbox/
│                   └── RuleSandboxTest.java          # 沙箱安全测试
```

**文件统计:** 主代码 47 个 Java 文件，测试 2 个 Java 文件，资源文件 3 个，构建文件 1 个。

---

## 二、各模块详细解析

### 2.1 启动入口

#### `RuleEngineApplication.java`
- **包:** `com.riskcontrol.ruleengine`
- **职责:** Spring Boot 应用启动入口，通过 `@SpringBootApplication` 注解触发自动配置与组件扫描
- **核心方法:** `main(String[] args)` - 调用 `SpringApplication.run()` 启动应用

---

### 2.2 `common/` - 公共模块

统一 API 响应封装与全局异常处理。

| 文件 | 类型 | 职责 |
|------|------|------|
| `ApiResponse.java` | 泛型包装类 | 统一响应格式，包含 `code`、`message`、`data` 字段；提供 `success()`、`error()` 静态工厂方法 |
| `GlobalExceptionHandler.java` | `@RestControllerAdvice` | 全局异常捕获：`IllegalArgumentException` 返回 400，其他异常返回 500，统一包装为 `ApiResponse` |

---

### 2.3 `model/` - 领域模型

风控规则引擎的核心领域对象，均为纯 POJO（使用 Lombok 注解）。

#### 枚举类型

| 文件 | 枚举值 | 说明 |
|------|--------|------|
| `ActionType.java` | `PASS`、`BLOCK`、`REVIEW`、`LIMIT` | 规则命中后的处置动作：放行/拦截/转人审/限流 |
| `RuleStatus.java` | `DRAFT`、`REVIEW`、`ACTIVE`、`DISABLED`、`ARCHIVED` | 规则生命周期状态：草稿/审核中/生效/禁用/归档 |
| `RuleScene.java` | `TRADE`、`MARKETING`、`ACCOUNT`、`CONTENT` | 风控业务场景：交易/营销/账号/内容 |

#### 数据模型

| 文件 | 职责 | 关键字段/方法 |
|------|------|---------------|
| `RuleDefinition.java` | 规则定义核心模型 | `ruleId`、`expression`（Aviator 表达式）、`scene`、`priority`、`status`、`actionType`、`grayPercent`、`currentVersion`；`isActive()` 判断是否生效，`shouldExecute(grayRoll)` 判断灰度是否命中 |
| `RuleVersion.java` | 规则历史版本快照 | `ruleId`、`version`、`expression`、`changeDescription`，用于版本回滚 |
| `CompiledRule.java` | 编译后的规则包装 | 持有 `RuleDefinition` + Aviator `Expression`；`getCacheKey()` 返回 `ruleId:version` |
| `FeatureContext.java` | 特征上下文 | 封装 `Map<String, Object> env`，支持 `putUser()`、`putRealTime()`、`putOffline()`、`putDevice()` 等前缀方法 |
| `RuleHitResult.java` | 单条规则执行结果 | `ruleId`、`hit`、`action`、`reason`、`errorMessage`、`executionTimeMs`；提供 `hit()`、`miss()`、`error()` 工厂方法；`merge()` 按 BLOCK > REVIEW > PASS 优先级合并 |
| `DecisionResult.java` | 最终决策结果 | `action`、`riskScore`、`hitResults`、`totalExecutionTimeMs`、`degraded`；提供 `pass()`、`block()`、`review()`、`degraded()` 工厂方法 |

---

### 2.4 `sandbox/` - 规则执行沙箱

提供安全隔离的 Aviator 表达式执行环境，是整个引擎的安全基石。

| 文件 | 职责 |
|------|------|
| `RuleSandbox.java` | 核心沙箱实现。创建隔离的 `AviatorEvaluatorInstance`，包含：**特性白名单**（禁用循环/赋值/new/lambda/静态方法等扩展特性）、**Java 类白名单**（仅允许 Math/String/基本类型等）、**双重超时保护**（Aviator 内置 `EVAL_TIMEOUT_MS` + 线程池 `Future` 硬超时兜底）、**表达式长度限制**。注册全部 5 个自定义函数 |
| `RuleSandboxException.java` | 沙箱异常，继承 `RuntimeException` |

**安全策略明细:**
- `Feature` 白名单：`EnumSet.noneOf(Feature.class)` - 禁用所有扩展特性，仅保留基础表达式能力
- 类白名单：`Math`、`String`、`Integer`、`Long`、`Double`、`Float`、`Boolean`、`Number`、`BigDecimal`、`BigInteger`
- 超时：默认 1000ms（可通过 `rule-engine.sandbox.execution-timeout-ms` 配置）
- 表达式长度限制：默认 10000 字符

---

### 2.5 `compiler/` - 规则编译模块

负责表达式校验、冲突检测与编译缓存。

| 文件 | 职责 | 依赖 |
|------|------|------|
| `RuleValidator.java` | 表达式语法校验，委托沙箱进行 Aviator 语法检查；提供 `validate()`（抛异常）和 `validateWithDetail()`（返回 `ValidationResult` record）两种方式 | `RuleSandbox` |
| `ConflictDetector.java` | 规则配置冲突检测：检查表达式非空、动作类型非空、优先级非负、灰度百分比 0-100 范围 | `RuleDefinition` |
| `RuleCompiler.java` | 规则编译器，带 `ConcurrentHashMap` 内存缓存（key=`ruleId:version`）；编译流程：查缓存 -> 校验 -> 冲突检测 -> 沙箱编译 -> 写缓存 | `RuleValidator`、`ConflictDetector`、`RuleSandbox` |
| `RuleCompileException.java` | 编译异常，继承 `RuntimeException` | - |

---

### 2.6 `dag/` - DAG 决策树模块

将规则按场景和特征条件组织为树形结构，执行时通过路由特征值做剪枝，只执行必要的规则子集。

| 文件 | 职责 |
|------|------|
| `DagNode.java` | 决策树节点，类型分 `ROOT`/`ROUTE`/`RULE_SET`；持有 `rules`（规则列表）、`children`（子节点）、`routingFeature`/`routingValue`（路由条件） |
| `DecisionTree.java` | 决策树核心。`build()` 按场景构建三层结构：场景节点 -> 规则集节点（通用/高风险/大额）。`getRulesToExecute()` 根据特征值做路由剪枝，跳过不满足阈值的规则集。`updateHitRate()` 使用 EMA（指数滑动平均）更新命中率，用于自适应调度优化 |

**决策树结构示例:**
```
ROOT
├── scene_TRADE
│   ├── 通用规则集（始终执行）
│   ├── 高风险规则集（路由条件：user.risk_level >= 3）
│   └── 大额规则集（路由条件：amount >= 10000）
├── scene_MARKETING
│   └── ...
└── scene_ACCOUNT
    └── ...
```

---

### 2.7 `executor/` - 规则执行器

| 文件 | 职责 |
|------|------|
| `RuleExecutor.java` | 规则批量执行器。`execute()` 遍历规则列表，对每条规则做灰度判断（随机数 < grayPercent），调用 `executeSingle()` 编译并执行。命中 BLOCK 时短路中断剩余规则。`executeSingle()` 编译表达式 -> 沙箱执行 -> 返回 `RuleHitResult`，异常情况下返回未命中 + 错误信息 |

---

### 2.8 `hotreload/` - 热更新模块

实现规则变更的实时感知与内存决策树重建。

| 文件 | 类型 | 职责 |
|------|------|------|
| `ConfigCenterInterface.java` | 接口 | 配置中心抽象，定义 `publishChange()`、`subscribe()`、`getName()` |
| `LocalConfigCenter.java` | 本地实现 | 基于内存 `List<Consumer>` 的发布-订阅模式，可扩展为 Nacos/Apollo 等远程配置中心 |
| `RuleChangeEvent.java` | 事件对象 | 规则变更事件，包含 `ruleId`、`ChangeType`（CREATE/UPDATE/DELETE/PUBLISH/ROLLBACK/GRAY_UPDATE）、`fromVersion`、`toVersion`、`operator` |
| `HotReloadManager.java` | 核心管理器 | 启动时订阅配置中心事件；`reloadAll()` 全量重建内存决策树 + 预编译所有规则；`reloadRule()` 单规则热加载；`evictRule()` 清除编译缓存；使用 `AtomicReference` 保证规则快照的原子切换 |

---

### 2.9 `version/` - 版本管理与灰度发布

| 文件 | 职责 |
|------|------|
| `VersionManager.java` | 版本生命周期管理：`createVersion()` 创建版本快照并记录审计日志；`diff()` 对比两个版本的字段差异（表达式/优先级/动作/灰度）；`audit()` 记录操作审计日志；`getVersions()` 按版本号倒序查询历史 |
| `VersionDiff.java` | 版本差异结果对象，包含 `List<FieldChange>` 变更字段列表，`FieldChange` 为 record 类型 |
| `GrayReleaseManager.java` | 灰度发布管理器：`shouldExecute()` 基于随机数判断灰度命中；`setGrayPercent()` 动态调整灰度比例；`promoteToFull()` 全量发布；`disableGray()` 关闭灰度 |

---

### 2.10 `function/` - Aviator 自定义函数库

扩展 Aviator 表达式能力的 5 个风控专用函数。

| 文件 | 函数名 | 签名 | 说明 |
|------|--------|------|------|
| `RegexMatchFunction.java` | `regex_match` | `(input, pattern) -> bool` | 正则匹配，返回是否匹配 |
| `TimeDiffFunction.java` | `time_diff` | `(t1, t2) -> long` | 计算两个时间戳差值（秒） |
| `StddevFunction.java` | `stddev` | `(values: List<Number>) -> double` | 计算列表标准差 |
| `PercentileFunction.java` | `percentile` | `(values: List<Number>, p: int) -> double` | 计算列表百分位值 |
| `GeoDistanceFunction.java` | `geo_distance` | `(lat1, lng1, lat2, lng2) -> double` | Haversine 公式计算地理距离（公里） |

---

### 2.11 `service/` - 核心业务服务

#### `RuleService.java`

规则引擎对外的业务入口，负责规则完整生命周期管理与在线执行。

**依赖注入:** `RuleRepository`、`VersionRepository`、`RuleCompiler`、`RuleValidator`、`RuleExecutor`、`HotReloadManager`、`LocalConfigCenter`、`VersionManager`

| 方法 | 职责 |
|------|------|
| `init()` | `@PostConstruct`，应用启动时加载所有 ACTIVE 规则到内存 |
| `reloadAllRules()` | 从数据库全量加载 ACTIVE 规则，按场景分组重建决策树 |
| `createRule(rule, operator)` | 创建规则：ID 去重 -> 表达式校验 -> 初始化 DRAFT/v1 -> 持久化 -> 记录初始版本 |
| `updateRule(ruleId, update, operator)` | 更新规则：校验 -> 版本递增 -> 更新字段 -> 记录版本快照 -> 发布热更新事件 |
| `publishRule(ruleId, operator)` | 发布规则：DRAFT -> ACTIVE -> 审计日志 -> 热更新 -> 全量重载 |
| `rollbackRule(ruleId, targetVersion, operator)` | 回滚规则：从版本快照恢复字段 -> 版本号回退 -> 审计 -> 热更新 |
| `deleteRule(ruleId, operator)` | 下线规则（软删除）：状态置为 DISABLED -> 审计 -> 热更新 |
| `execute(scene, context)` | 在线决策：DAG 剪枝筛选规则 -> 执行器批量求值 -> 更新命中率 -> 按 BLOCK > REVIEW > PASS 返回 |
| `testRule(expression, context)` | 试运行：不入库，构造临时规则在内存中执行，用于编辑时实时验证 |

---

### 2.12 `controller/` - REST API 控制层

所有接口统一返回 `ApiResponse<T>`，基础路径为 `/rule-engine/api`。

#### `RuleManageController.java` - 规则管理 (`/api/rules`)

| HTTP 方法 | 路径 | 说明 |
|-----------|------|------|
| POST | `/api/rules` | 创建规则（Header: `X-Operator`） |
| PUT | `/api/rules/{ruleId}` | 更新规则 |
| POST | `/api/rules/{ruleId}/publish` | 发布规则 |
| POST | `/api/rules/{ruleId}/rollback/{version}` | 回滚到指定版本 |
| DELETE | `/api/rules/{ruleId}` | 下线规则（软删除） |
| GET | `/api/rules` | 查询全部规则 |
| GET | `/api/rules/scene/{scene}` | 按场景查询规则 |
| GET | `/api/rules/{ruleId}` | 查询单条规则 |
| POST | `/api/rules/reload` | 手动全量重载 |

#### `RuleExecuteController.java` - 规则执行 (`/api/rules`)

| HTTP 方法 | 路径 | 说明 |
|-----------|------|------|
| POST | `/api/rules/execute` | 在线执行规则决策（请求体含 `scene` + `features` Map） |
| POST | `/api/rules/test` | 试运行表达式（请求体含 `expression` + `features` Map） |

#### `VersionController.java` - 版本管理 (`/api/versions`)

| HTTP 方法 | 路径 | 说明 |
|-----------|------|------|
| GET | `/api/versions/{ruleId}` | 查询规则版本列表 |
| GET | `/api/versions/{ruleId}/{version}` | 查询指定版本 |
| GET | `/api/versions/{ruleId}/diff/{v1}/{v2}` | 版本差异对比 |
| GET | `/api/versions/{ruleId}/audit` | 查询审计日志 |

#### `TemplateController.java` - 模板管理 (`/api/templates`)

| HTTP 方法 | 路径 | 说明 |
|-----------|------|------|
| GET | `/api/templates` | 列出所有模板 |
| GET | `/api/templates/{templateId}` | 查询模板详情 |
| POST | `/api/templates/{templateId}/instantiate` | 实例化模板（替换占位符 `${...}`） |

---

### 2.13 `template/` - 规则模板模块

| 文件 | 职责 |
|------|------|
| `RuleTemplate.java` | 模板数据模型，包含 `templateId`、`expressionTemplate`（含 `${placeholder}` 占位符）、`placeholders`（占位符列表） |
| `TemplateRegistry.java` | 模板注册中心，`@PostConstruct` 时预注册 5 个内置模板：薅羊毛检测、大额异常交易、新用户风险、新设备登录、退款欺诈。`instantiate()` 方法替换 `${...}` 占位符生成具体表达式 |

**内置模板列表:**

| 模板ID | 名称 | 场景 | 动作 |
|--------|------|------|------|
| `TPL_WOOL` | 薅羊毛检测模板 | MARKETING | BLOCK |
| `TPL_LARGE_AMOUNT` | 大额异常交易模板 | TRADE | REVIEW |
| `TPL_NEW_USER` | 新用户风险模板 | TRADE | REVIEW |
| `TPL_NEW_DEVICE` | 新设备登录模板 | ACCOUNT | REVIEW |
| `TPL_REFUND_FRAUD` | 退款欺诈模板 | TRADE | BLOCK |

---

### 2.14 `repository/` - JPA 持久化层

| 文件 | 类型 | 对应表 | 职责 |
|------|------|--------|------|
| `RuleDefinitionEntity.java` | `@Entity` | `rule_definition` | 规则定义实体，包含规则ID、名称、场景、表达式、状态、优先级、动作类型、灰度比例、版本号等字段；`getFeatureList()` 将逗号分隔的 features 字符串转为 List |
| `RuleVersionEntity.java` | `@Entity` | `rule_version` | 规则版本快照实体，记录每次变更的历史版本 |
| `AuditLogEntity.java` | `@Entity` | `rule_audit_log` | 审计日志实体，记录操作动作、操作人、版本变更信息 |
| `RuleRepository.java` | `JpaRepository` | - | 规则定义 Repository，提供 `findByRuleId()`、`findByStatus()`、`findBySceneAndStatus()`、`existsByRuleId()` 等查询 |
| `VersionRepository.java` | `JpaRepository` | - | 版本 Repository，提供 `findByRuleIdOrderByVersionDesc()`、`findByRuleIdAndVersion()` |
| `AuditLogRepository.java` | `JpaRepository` | - | 审计日志 Repository，提供 `findByRuleIdOrderByCreatedAtDesc()` |

---

### 2.15 `config/` - 配置模块

| 文件 | 职责 |
|------|------|
| `AviatorConfig.java` | Aviator 配置入口。函数注册与安全限制已迁移至 `RuleSandbox`，本类仅注入 `RuleSandbox` 确保沙箱在 Aviator 使用前完成初始化（Spring 依赖注入保证顺序） |

---

## 三、资源文件

### `application.yml`

```yaml
server:
  port: 8080
  servlet:
    context-path: /rule-engine

spring:
  datasource:
    url: jdbc:h2:mem:rule_engine;DB_CLOSE_DELAY=-1;MODE=MySQL
    driver-class-name: org.h2.Driver
  jpa:
    hibernate:
      ddl-auto: none
  sql:
    init:
      mode: always          # 启动时自动执行 schema.sql + data.sql

rule-engine:
  sandbox:
    enabled: true
    execution-timeout-ms: 1000
    max-expression-length: 10000
  dag:
    auto-optimize: true
    optimize-interval: 300
  gray-release:
    default-percent: 5
  version:
    max-versions: 10
```

### `schema.sql`

定义 3 张数据库表：
- **`rule_definition`** - 规则定义主表，包含规则ID、名称、场景、表达式、状态、优先级、动作类型、灰度比例、版本号等
- **`rule_version`** - 规则版本快照表，按 `(rule_id, version)` 联合唯一
- **`rule_audit_log`** - 审计日志表，记录操作动作、操作人、版本变更

### `data.sql`

预置 3 条 ACTIVE 状态的种子规则：
- `TRADE_LARGE_AMOUNT_001` - 大额异常交易检测（REVIEW）
- `MARKETING_WOOL_001` - 营销薅羊毛检测（BLOCK）
- `ACCOUNT_NEW_DEVICE_001` - 新设备登录检测（REVIEW，灰度50%）

---

## 四、测试代码

### `RuleServiceTest.java`

集成测试（`@SpringBootTest` + `@Transactional`），覆盖：
- 规则创建（状态初始化为 DRAFT/v1）
- 规则执行命中（BLOCK）
- 规则未命中（PASS）
- 版本回滚（恢复表达式和版本号）
- 表达式试运行
- 自定义函数调用（`regex_match`）

### `RuleSandboxTest.java`

沙箱安全单元测试，覆盖：
- 正常表达式执行成功
- 三元表达式执行成功
- 自定义函数执行成功
- `new` 关键字被拦截
- `for` 循环被拦截
- `lambda` 被拦截
- `let` 赋值被拦截
- 静态方法调用被拦截
- 超长表达式被拦截
- 空表达式被拦截
- 执行超时被拦截（ReDoS 攻击防护）
- 沙箱关闭时允许所有操作

---

## 五、架构依赖关系

```
                    ┌─────────────────────────────────────────────┐
                    │              Controller 层                   │
                    │  RuleManageController                        │
                    │  RuleExecuteController                       │
                    │  VersionController                           │
                    │  TemplateController                          │
                    └──────────────────┬──────────────────────────┘
                                       │
                    ┌──────────────────▼──────────────────────────┐
                    │              Service 层                      │
                    │  RuleService (核心业务入口)                   │
                    └──┬───────┬───────┬───────┬───────┬─────────┘
                       │       │       │       │       │
          ┌────────────▼┐ ┌───▼──┐ ┌──▼───┐ ┌▼──────┐ ┌▼──────────┐
          │ VersionMgr  │ │DAG   │ │Execu-│ │HotRe- │ │Repository │
          │ GrayRelease │ │Decision│ │tor  │ │loadMgr│ │ (JPA)     │
          └─────────────┘ │Tree  │ │      │ │       │ └───────────┘
                          └──────┘ └──┬───┘ └──┬────┘
                                     │        │
                          ┌──────────▼──┐ ┌───▼──────────┐
                          │ RuleCompiler│ │ RuleSandbox   │
                          │ Validator   │ │ (安全隔离)     │
                          │ ConflictDet │ │   └ Functions │
                          └─────────────┘ └──────────────┘
```

**核心数据流:**
1. **规则创建/更新:** Controller -> RuleService -> RuleValidator(校验) -> RuleRepository(持久化) -> VersionManager(版本快照+审计) -> LocalConfigCenter(发布变更事件) -> HotReloadManager(重建决策树)
2. **规则执行:** Controller -> RuleService.execute() -> DecisionTree.getRulesToExecute()(DAG剪枝) -> RuleExecutor.execute()(灰度+编译+沙箱执行) -> DecisionResult(聚合决策)
3. **规则回滚:** Controller -> RuleService.rollbackRule() -> VersionRepository(查历史快照) -> RuleRepository(恢复字段) -> HotReloadManager(重建决策树)
