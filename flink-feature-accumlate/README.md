# Flink 实时特征计算工程

基于飞书文档「特征计算技术方案」9.2 节实时特征计算方案实现。

## 项目结构

```
flink-feature-accumlate/
├── pom.xml                          # Flink 1.18.1 + Kafka + Jedis
└── src/main/java/com/riskcontrol/feature/
    ├── FeatureJob.java              # 主作业: Kafka Source -> 特征计算 -> Redis Sink
    ├── model/
    │   ├── RiskEvent.java                       # 风控事件模型
    │   ├── FeatureResult.java                   # 特征计算结果
    │   ├── RiskEventDeserializationSchema.java  # Kafka JSON 反序列化
    │   ├── UserWindowAccumulator.java           # 用户窗口累加器
    │   ├── DeviceWindowAccumulator.java         # 设备窗口累加器
    │   └── IPWindowAccumulator.java             # IP窗口累加器
    ├── function/
    │   ├── UserWindowAggregateFunctions.java    # 用户: 5min交易/1h统计/10min登录
    │   ├── UserStateProcessFunction.java        # 用户: 设备去重/首交/连续失败/风险评分
    │   ├── DeviceWindowAggregateFunctions.java  # 设备: 5min交易/1h账号/10min IP
    │   ├── DeviceStateProcessFunction.java      # 设备: 账号集合TTL/风险等级/首次出现
    │   ├── IPWindowAggregateFunctions.java      # IP: 5min交易/10min账号设备/1h退款率
    │   ├── IPStateProcessFunction.java          # IP: 风险评分/黑名单标记
    │   └── KeySettingWindowFunction.java        # 窗口结果设置EntityKey
    └── sink/
        └── RedisFeatureSink.java                # Redis Pipeline批量写入(100条/50ms)
```

## 文档规格映射

| 文档要求 | 实现位置 |
|---------|---------|
| RocksDB + 增量Checkpoint, 30s间隔 | `FeatureJob.java` env配置 |
| Exactly-Once, 非对齐Checkpoint | `FeatureJob.java` checkpoint配置 |
| Watermark BoundedOutOfOrderness(10s) | `FeatureJob.java` watermarkStrategy |
| Source并行度=48, KeyBy=64, Sink=16 | `FeatureJob.java` setParallelism |
| Sliding Window: 5min/10min/1h | `*WindowAggregateFunctions.java` |
| KeyedProcessFunction + ValueState/MapState | `*StateProcessFunction.java` |
| StateTtlConfig TTL=1h + RocksDB压缩清理 | `UserStateProcessFunction.java` open() |
| Redis Pipeline批量写入(100条/50ms, TTL=1h) | `RedisFeatureSink.java` |
| 用户维度25+特征 | 用户维度3窗口+4状态特征 |
| 设备维度特征 | 设备维度3窗口+3状态特征 |
| IP维度特征 | IP维度3窗口+2状态特征 |

## 运行命令

```bash
flink run -c com.riskcontrol.feature.FeatureJob target/flink-feature-accumlate-1.0.0.jar \
  --kafka.brokers=xxx:9092 --kafka.topic=risk-events --redis.host=xxx --checkpoint.path=s3://...
```
