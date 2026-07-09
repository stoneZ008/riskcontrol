# 风控特征服务 (Feature Service)

> **项目名称:** feature-service  
> **版本:** 1.0.0  
> **描述:** 风控特征服务 - 实时/离线特征统一供给  
> **技术栈:** Spring Boot 3.2.5 / Java 21 / Spring Data Redis (Lettuce) / Spring Data JPA / H2 / Caffeine / Lombok

---

## 一、系统定位

feature-service 是风控体系的**特征统一供给层**，位于 Flink 实时计算和规则引擎之间：

```
Kafka (risk-events)
  -> Flink (flink-feature-accumlate) -> Redis (22个实时特征, TTL=1h)
                                            |
H2 (离线特征)  ──────────────────────── feature-service (port 8082)
                                            |
Trade Request 参数 ────────────────────────┘
                                            |
                                            v
                                    risk-trade (port 8081) -> rule-engine (port 8080)
```

**核心职责:**
1. 从 Redis 批量读取 Flink 写入的实时特征（user/device/IP 三维度, 22个特征）
2. 从 H2 读取离线特征（用户注册天数、风险等级、30天退款率等）
3. 派生特征计算（如 `device.is_new` = 首次出现时间 < 24h）
4. 透传请求参数特征（amount, 经纬度等）
5. 统一映射为规则引擎期望的 `Map<String, Object>` 格式（`user.`/`real_time.`/`offline.`/`device.` 前缀）
6. 降级容错：Redis不可用时返回缓存快照/默认值

---

## 二、目录结构

```
feature-service/
├── pom.xml                                    # Maven 构建配置
├── PROJECT_STRUCTURE.md                       # 本文档
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/riskcontrol/feature/
│   │   │       ├── FeatureServiceApplication.java              # Spring Boot 启动入口
│   │   │       ├── common/
│   │   │       │   ├── ApiResponse.java                        # 统一响应封装
│   │   │       │   └── GlobalExceptionHandler.java             # 全局异常处理
│   │   │       ├── config/
│   │   │       │   ├── FeatureServiceProperties.java           # 配置属性绑定
│   │   │       │   ├── CacheConfig.java                        # Caffeine 缓存配置
│   │   │       │   └── FeatureMappingConfig.java               # 22个实时特征映射表
│   │   │       ├── controller/
│   │   │       │   └── FeatureController.java                  # REST API 控制层
│   │   │       ├── degradation/
│   │   │       │   └── FeatureDegradationManager.java          # 熔断降级管理
│   │   │       ├── model/
│   │   │       │   ├── EntityType.java                         # 实体类型枚举 (USER/DEVICE/IP)
│   │   │       │   ├── FeatureSource.java                      # 特征来源枚举
│   │   │       │   ├── FeatureQueryRequest.java                # 批量查询请求DTO
│   │   │       │   ├── FeatureQueryResponse.java               # 查询响应DTO
│   │   │       │   └── FeatureMapping.java                     # 特征映射定义
│   │   │       ├── repository/
│   │   │       │   ├── UserOfflineFeatureEntity.java           # 用户离线特征Entity
│   │   │       │   ├── DeviceOfflineFeatureEntity.java         # 设备离线特征Entity
│   │   │       │   ├── IpOfflineFeatureEntity.java             # IP离线特征Entity
│   │   │       │   ├── UserOfflineFeatureRepository.java       # 用户Repository
│   │   │       │   ├── DeviceOfflineFeatureRepository.java     # 设备Repository
│   │   │       │   └── IpOfflineFeatureRepository.java         # IP Repository
│   │   │       └── service/
│   │   │           ├── FeatureAssemblyService.java             # 特征组装核心服务
│   │   │           ├── RealTimeFeatureService.java             # Redis实时特征获取
│   │   │           ├── OfflineFeatureService.java              # H2离线特征获取
│   │   │           ├── DerivedFeatureService.java              # 派生特征计算
│   │   │           └── FeatureMappingService.java              # 特征名映射与类型转换
│   │   └── resources/
│   │       ├── application.yml                                 # 应用配置
│   │       ├── schema.sql                                      # 数据库表结构
│   │       └── data.sql                                        # 初始化种子数据
│   └── test/
│       └── java/
│           └── com/riskcontrol/feature/
│               └── FeatureServiceIntegrationTest.java          # 集成测试 (7个)
```

---

## 三、特征体系

### 3.1 实时特征（22个，来自Redis，由Flink写入）

Redis Key格式: `{entityType}:{entityKey}:{featureName}`，TTL=1小时。

| 维度 | Redis Feature Name | 输出 Key | 类型 | 归一化 |
|------|-------------------|----------|------|--------|
| **User (10)** | user_trade_count_5min | real_time.trade_count_5min | LONG | - |
| | user_trade_amount_5min | real_time.trade_amount_5min | DOUBLE | - |
| | user_trade_count_1h | real_time.trade_count_1h | LONG | - |
| | user_refund_count_1h | real_time.refund_count_1h | LONG | - |
| | user_coupon_count_1h | real_time.coupon_count_1h | LONG | - |
| | user_login_count_10min | real_time.login_count_10min | LONG | - |
| | user_device_count | real_time.user_device_count | INT | - |
| | user_first_trade_time | real_time.user_first_trade_time | LONG | - |
| | user_consecutive_failures | real_time.consecutive_failures | INT | - |
| | user_risk_score | real_time.user_risk_score | DOUBLE | - |
| **Device (6)** | device_trade_count_5min | real_time.device_trade_count_5min | LONG | - |
| | device_accounts_1h | real_time.device_accounts_1h | INT | - |
| | device_ip_count_10min | real_time.device_ip_count_10min | INT | - |
| | device_account_count | real_time.device_account_count | INT | - |
| | device_risk_level | real_time.device_risk_level | INT | - |
| | device_first_seen | real_time.device_first_seen | LONG | - |
| **IP (6)** | ip_trade_count_5min | real_time.ip_trade_count_5min | LONG | - |
| | ip_account_count_10min | real_time.ip_account_count_10min | INT | - |
| | ip_device_count_10min | real_time.ip_device_count_10min | INT | - |
| | ip_refund_rate_1h | real_time.ip_refund_rate_1h | DOUBLE | - |
| | ip_risk_score | real_time.ip_risk_score | DOUBLE | DIVIDE_100 (0-100 → 0-1) |
| | ip_blacklist_flag | real_time.ip_blacklist_flag | BOOLEAN | TO_BOOLEAN |

### 3.2 离线特征（来自H2）

| 输出 Key | 数据源 | 类型 | 默认值 | 说明 |
|----------|--------|------|--------|------|
| user.risk_level | user_offline_feature | INT | 1 | 用户风险等级 1-5 |
| user.register_days | user_offline_feature | INT | 0 | 注册天数 |
| offline.refund_rate_30d | user_offline_feature | DOUBLE | 0.0 | 30天退款率 |
| coupon_count_today | user_offline_feature | INT | 0 | 今日领券数 |
| user.vip_level | user_offline_feature | INT | 0 | VIP等级 |
| user.total_trade_count | user_offline_feature | LONG | 0 | 历史交易总数 |
| user.total_trade_amount | user_offline_feature | DOUBLE | 0.0 | 历史交易总额 |
| last_login | user_offline_feature | LONG | 0 | 最后登录时间 |
| user.account_status | user_offline_feature | STRING | ACTIVE | 账户状态 |
| device.is_known_device | device_offline_feature | BOOLEAN | false | 是否已知设备 |
| device.device_type | device_offline_feature | STRING | UNKNOWN | 设备类型 |
| device.os_type | device_offline_feature | STRING | UNKNOWN | 操作系统 |
| device.first_seen_time | device_offline_feature | LONG | 0 | 首次出现时间 |
| ip.is_blacklisted | ip_offline_feature | BOOLEAN | false | 是否黑名单 |
| ip.country | ip_offline_feature | STRING | CN | 国家 |
| ip.province | ip_offline_feature | STRING | - | 省份 |
| ip.city | ip_offline_feature | STRING | - | 城市 |
| ip.isp | ip_offline_feature | STRING | - | 运营商 |
| ip.risk_label | ip_offline_feature | STRING | NORMAL | 风险标签 |

### 3.3 派生特征（自动计算）

| 输出 Key | 计算逻辑 |
|----------|---------|
| device.is_new | `device_first_seen` 或 `device.first_seen_time` 在阈值(24h)内 |
| user.is_new | `user.register_days < 7` |
| now | 当前时间戳（未被请求参数覆盖时） |
| real_time.ip_risk_score | IP在黑名单时默认为1.0 |

### 3.4 请求参数特征（透传）

由调用方（risk-trade）在 `requestParams` 中传入，直接放入特征Map：
- `amount` - 交易金额
- `ip_lat`, `ip_lng` - IP经纬度
- `addr_lat`, `addr_lng` - 地址经纬度
- `now` - 当前时间戳
- 其他自定义参数

---

## 四、API接口

基础路径: `http://localhost:8082/feature-service`

### 4.1 批量特征查询

```
POST /api/features/query
Content-Type: application/json
```

**请求体:**
```json
{
  "userId": "U1001",
  "deviceId": "D2001",
  "ip": "10.0.0.1",
  "scene": "TRADE",
  "requestParams": {
    "amount": 15000,
    "ip_lat": 39.9,
    "ip_lng": 116.4
  },
  "includeSource": true
}
```

**响应:**
```json
{
  "code": 0,
  "message": "success",
  "data": {
    "features": {
      "user.risk_level": 3,
      "user.register_days": 15,
      "real_time.trade_count_5min": 6,
      "amount": 15000,
      "device.is_new": false,
      "now": 1720000700000
    },
    "sources": {
      "user.risk_level": "OFFLINE",
      "real_time.trade_count_5min": "REAL_TIME",
      "amount": "REQUEST",
      "device.is_new": "DERIVED"
    },
    "degraded": false,
    "degradationReason": null,
    "latencyMs": 15
  }
}
```

### 4.2 按维度查询实体特征

```
GET /api/features/{entityType}/{entityId}
```

示例: `GET /api/features/user/U1001`

返回该实体的所有实时特征（来自Redis）。

### 4.3 查询单个特征

```
GET /api/features/{entityType}/{entityId}/{featureName}
```

### 4.4 Redis健康检查

```
GET /api/features/health/redis
```

---

## 五、降级机制

### 熔断器状态机

```
CLOSED (正常) --错误率>50%--> OPEN (熔断) --30s后--> HALF_OPEN (探测) --> CLOSED/OPEN
```

| 配置项 | 默认值 | 说明 |
|--------|--------|------|
| feature-service.degradation.enabled | true | 是否启用降级 |
| feature-service.degradation.error-threshold | 10 | 触发检测的最小请求数 |
| feature-service.degradation.error-rate-threshold | 0.5 | 错误率阈值 |
| feature-service.degradation.recovery-time-seconds | 30 | 熔断恢复时间 |

### 降级行为

1. **Redis不可用时:** 返回Caffeine缓存的特征快照；无快照时返回配置的默认值
2. **H2查询失败:** 返回字段默认值（risk_level=1, register_days=0等）
3. **请求参数:** 始终透传，不受降级影响

---

## 六、缓存策略

| 缓存 | TTL | 最大容量 | 用途 |
|------|-----|---------|------|
| offlineFeatureCache | 300s | 100,000 | 离线特征缓存 |
| realtimeSnapshotCache | 60s | 100,000 | 实时特征快照（降级用） |
| entityFeatureCache | 60s | 100,000 | 实体特征缓存 |

---

## 七、与上游系统对接

### 7.1 Flink -> Redis -> Feature Service

Flink将特征写入Redis的key格式: `{entityType}:{entityKey}:{featureName}`

Feature Service的`FeatureMappingConfig`定义了22个映射规则，将Redis特征名映射为规则引擎期望的输出key。

### 7.2 risk-trade -> Feature Service

risk-trade的`FeatureService`当前使用Mock实现，对接时替换为HTTP调用：

```java
// risk-trade 调用示例
FeatureQueryRequest request = new FeatureQueryRequest();
request.setUserId(ctx.getUserId());
request.setDeviceId(ctx.getDeviceId());
request.setIp(ctx.getIp());
request.setRequestParams(Map.of("amount", ctx.getAmount()));

// POST http://localhost:8082/feature-service/api/features/query
FeatureQueryResponse response = restTemplate.postForObject(
    "http://localhost:8082/feature-service/api/features/query",
    request, FeatureQueryResponse.class);

// 直接将 response.getFeatures() 传给规则引擎
ruleEngineClient.execute(scene, response.getFeatures());
```

### 7.3 Feature Service -> rule-engine

Feature Service输出的`features` Map可直接作为规则引擎`/api/rules/execute`接口的`features`参数：

```json
{
  "scene": "TRADE",
  "features": {
    "amount": 15000,
    "user.risk_level": 3,
    "real_time.trade_count_5min": 6,
    "real_time.device_accounts_1h": 5,
    "device.is_new": false
  }
}
```

---

## 八、运行与测试

### 启动

```bash
mvn spring-boot:run
# 或指定Redis地址
REDIS_HOST=192.168.1.100 mvn spring-boot:run
```

### 测试

```bash
mvn test
```

7个集成测试覆盖：
- 离线特征查询
- 请求参数透传
- 不存在用户的默认值
- 全字段查询（user+device+ip+requestParams）
- 派生特征计算（device.is_new, user.is_new, now）
- VIP用户特征
- 空请求处理
