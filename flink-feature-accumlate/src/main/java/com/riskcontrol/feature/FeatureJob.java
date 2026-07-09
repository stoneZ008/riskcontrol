package com.riskcontrol.feature;

import com.riskcontrol.feature.function.*;
import com.riskcontrol.feature.model.FeatureResult;
import com.riskcontrol.feature.model.RiskEvent;
import com.riskcontrol.feature.model.RiskEventDeserializationSchema;
import com.riskcontrol.feature.sink.RedisFeatureSink;
import org.apache.flink.api.common.eventtime.WatermarkStrategy;
import org.apache.flink.api.common.restartstrategy.RestartStrategies;
import org.apache.flink.connector.kafka.source.KafkaSource;
import org.apache.flink.connector.kafka.source.enumerator.initializer.OffsetsInitializer;
import org.apache.flink.contrib.streaming.state.EmbeddedRocksDBStateBackend;
import org.apache.flink.streaming.api.CheckpointingMode;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.streaming.api.environment.CheckpointConfig;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.streaming.api.windowing.assigners.SlidingEventTimeWindows;
import org.apache.flink.streaming.api.windowing.time.Time;

import java.time.Duration;

public class FeatureJob {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FeatureJob.class);

    public static void main(String[] args) throws Exception {

        // ========== Parameters ==========
        String kafkaBrokers = getArg(args, "kafka.brokers", "localhost:9092");
        String kafkaTopic = getArg(args, "kafka.topic", "risk-events");
        String kafkaGroup = getArg(args, "kafka.group", "feature-compute-group");
        String redisHost = getArg(args, "redis.host", "localhost");
        int redisPort = Integer.parseInt(getArg(args, "redis.port", "6379"));
        String redisPassword = getArg(args, "redis.password", "");
        String checkpointPath = getArg(args, "checkpoint.path", "s3://risk-control/checkpoints/");
        int sourceParallelism = Integer.parseInt(getArg(args, "parallelism.source", "48"));
        int operatorParallelism = Integer.parseInt(getArg(args, "parallelism.operator", "64"));
        int sinkParallelism = Integer.parseInt(getArg(args, "parallelism.sink", "16"));

        // ========== Environment Setup ==========
        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();
        env.setParallelism(operatorParallelism);

        // Checkpoint: 30s interval, RocksDB incremental, S3 storage, unaligned
        env.enableCheckpointing(30000);
        env.getCheckpointConfig().setCheckpointingMode(CheckpointingMode.EXACTLY_ONCE);
        env.getCheckpointConfig().setCheckpointStorage(checkpointPath);
        env.getCheckpointConfig().setMinPauseBetweenCheckpoints(10000);
        env.getCheckpointConfig().setCheckpointTimeout(120000);
        env.getCheckpointConfig().enableUnalignedCheckpoints();
        env.getCheckpointConfig().setExternalizedCheckpointCleanup(
                CheckpointConfig.ExternalizedCheckpointCleanup.RETAIN_ON_CANCELLATION);

        // State Backend: RocksDB
        env.setStateBackend(new EmbeddedRocksDBStateBackend());

        // Restart Strategy: 3 retries, 1min delay
        env.setRestartStrategy(RestartStrategies.fixedDelayRestart(3, org.apache.flink.api.common.time.Time.minutes(1)));

        // ========== Kafka Source ==========
        KafkaSource<RiskEvent> kafkaSource = KafkaSource.<RiskEvent>builder()
                .setBootstrapServers(kafkaBrokers)
                .setTopics(kafkaTopic)
                .setGroupId(kafkaGroup)
                .setStartingOffsets(OffsetsInitializer.committedOffsets())
                .setValueOnlyDeserializer(new RiskEventDeserializationSchema())
                .build();

        // ========== Watermark Strategy: BoundedOutOfOrderness(10s) ==========
        WatermarkStrategy<RiskEvent> watermarkStrategy = WatermarkStrategy
                .<RiskEvent>forBoundedOutOfOrderness(Duration.ofSeconds(10))
                .withTimestampAssigner((event, ts) -> event.getTimestamp() != null ? event.getTimestamp() : 0L)
                .withIdleness(Duration.ofSeconds(30));

        // ========== Source ==========
        DataStream<RiskEvent> eventStream = env
                .fromSource(kafkaSource, watermarkStrategy, "kafka-risk-event-source")
                .setParallelism(sourceParallelism)
                .filter(event -> event != null && event.getEventType() != null)
                .name("filter-valid-events")
                .setParallelism(operatorParallelism);

        // ========== Compute Features by Dimension ==========
        DataStream<FeatureResult> userFeatures = computeUserFeatures(eventStream);
        DataStream<FeatureResult> deviceFeatures = computeDeviceFeatures(eventStream);
        DataStream<FeatureResult> ipFeatures = computeIPFeatures(eventStream);

        // ========== Union All Features ==========
        DataStream<FeatureResult> allFeatures = userFeatures
                .union(deviceFeatures)
                .union(ipFeatures);

        // ========== Redis Sink: Pipeline batch write, 100 entries or 50ms flush ==========
        RedisFeatureSink redisSink = new RedisFeatureSink(
                redisHost, redisPort, redisPassword,
                100, 50L, 3600);

        allFeatures
                .addSink(redisSink)
                .name("redis-feature-sink")
                .setParallelism(sinkParallelism);

        log.info("Starting FeatureJob: kafka={}, redis={}:{}, checkpoint={}",
                kafkaBrokers, redisHost, redisPort, checkpointPath);

        env.execute("RiskControlFeatureJob");
    }

    // ==================== User Dimension Features ====================
    private static DataStream<FeatureResult> computeUserFeatures(DataStream<RiskEvent> eventStream) {

        // 5min sliding window: user_trade_count_5min, user_trade_amount_5min
        DataStream<FeatureResult> trade5min = eventStream
                .filter(e -> "TRADE".equals(e.getEventType()))
                .keyBy(RiskEvent::getUserId)
                .window(SlidingEventTimeWindows.of(Time.minutes(5), Time.minutes(1)))
                .aggregate(
                        new UserWindowAggregateFunctions.TradeAggregate5min(),
                        new KeySettingWindowFunction())
                .name("user-trade-5min-window");

        // 1h sliding window: user_trade_count_1h, user_refund_count_1h, user_coupon_count_1h
        DataStream<FeatureResult> hourly = eventStream
                .keyBy(RiskEvent::getUserId)
                .window(SlidingEventTimeWindows.of(Time.minutes(60), Time.minutes(5)))
                .aggregate(
                        new UserWindowAggregateFunctions.HourlyAggregate(),
                        new KeySettingWindowFunction())
                .name("user-hourly-window");

        // 10min sliding window: user_login_count_10min
        DataStream<FeatureResult> login10min = eventStream
                .filter(e -> "LOGIN".equals(e.getEventType()))
                .keyBy(RiskEvent::getUserId)
                .window(SlidingEventTimeWindows.of(Time.minutes(10), Time.minutes(1)))
                .aggregate(
                        new UserWindowAggregateFunctions.LoginAggregate10min(),
                        new KeySettingWindowFunction())
                .name("user-login-10min-window");

        // State features: user_device_count, user_first_trade_time,
        //                 user_consecutive_failures, user_risk_score
        DataStream<FeatureResult> stateFeatures = eventStream
                .filter(e -> e.getUserId() != null)
                .keyBy(RiskEvent::getUserId)
                .process(new UserStateProcessFunction())
                .name("user-state-process");

        return trade5min.union(hourly).union(login10min).union(stateFeatures);
    }

    // ==================== Device Dimension Features ====================
    private static DataStream<FeatureResult> computeDeviceFeatures(DataStream<RiskEvent> eventStream) {

        // 5min sliding window: device_trade_count_5min
        DataStream<FeatureResult> trade5min = eventStream
                .filter(e -> "TRADE".equals(e.getEventType()) && e.getDeviceId() != null)
                .keyBy(RiskEvent::getDeviceId)
                .window(SlidingEventTimeWindows.of(Time.minutes(5), Time.minutes(1)))
                .aggregate(
                        new DeviceWindowAggregateFunctions.TradeAggregate5min(),
                        new KeySettingWindowFunction())
                .name("device-trade-5min-window");

        // 1h sliding window: device_accounts_1h
        DataStream<FeatureResult> accounts1h = eventStream
                .filter(e -> e.getDeviceId() != null)
                .keyBy(RiskEvent::getDeviceId)
                .window(SlidingEventTimeWindows.of(Time.minutes(60), Time.minutes(5)))
                .aggregate(
                        new DeviceWindowAggregateFunctions.AccountsAggregate1h(),
                        new KeySettingWindowFunction())
                .name("device-accounts-1h-window");

        // 10min sliding window: device_ip_count_10min
        DataStream<FeatureResult> ipCount10min = eventStream
                .filter(e -> e.getDeviceId() != null)
                .keyBy(RiskEvent::getDeviceId)
                .window(SlidingEventTimeWindows.of(Time.minutes(10), Time.minutes(1)))
                .aggregate(
                        new DeviceWindowAggregateFunctions.IPCountAggregate10min(),
                        new KeySettingWindowFunction())
                .name("device-ip-count-10min-window");

        // State features: device_account_set, device_risk_level, device_first_seen
        DataStream<FeatureResult> stateFeatures = eventStream
                .filter(e -> e.getDeviceId() != null)
                .keyBy(RiskEvent::getDeviceId)
                .process(new DeviceStateProcessFunction())
                .name("device-state-process");

        return trade5min.union(accounts1h).union(ipCount10min).union(stateFeatures);
    }

    // ==================== IP Dimension Features ====================
    private static DataStream<FeatureResult> computeIPFeatures(DataStream<RiskEvent> eventStream) {

        // 5min sliding window: ip_trade_count_5min
        DataStream<FeatureResult> trade5min = eventStream
                .filter(e -> "TRADE".equals(e.getEventType()) && e.getIp() != null)
                .keyBy(RiskEvent::getIp)
                .window(SlidingEventTimeWindows.of(Time.minutes(5), Time.minutes(1)))
                .aggregate(
                        new IPWindowAggregateFunctions.TradeAggregate5min(),
                        new KeySettingWindowFunction())
                .name("ip-trade-5min-window");

        // 10min sliding window: ip_account_count_10min, ip_device_count_10min
        DataStream<FeatureResult> accountDevice10min = eventStream
                .filter(e -> e.getIp() != null)
                .keyBy(RiskEvent::getIp)
                .window(SlidingEventTimeWindows.of(Time.minutes(10), Time.minutes(1)))
                .aggregate(
                        new IPWindowAggregateFunctions.AccountDeviceAggregate10min(),
                        new KeySettingWindowFunction())
                .name("ip-account-device-10min-window");

        // 1h sliding window: ip_refund_rate_1h
        DataStream<FeatureResult> refundRate1h = eventStream
                .filter(e -> e.getIp() != null)
                .keyBy(RiskEvent::getIp)
                .window(SlidingEventTimeWindows.of(Time.minutes(60), Time.minutes(5)))
                .aggregate(
                        new IPWindowAggregateFunctions.RefundRateAggregate1h(),
                        new KeySettingWindowFunction())
                .name("ip-refund-rate-1h-window");

        // State features: ip_risk_score, ip_blacklist_flag
        DataStream<FeatureResult> stateFeatures = eventStream
                .filter(e -> e.getIp() != null)
                .keyBy(RiskEvent::getIp)
                .process(new IPStateProcessFunction())
                .name("ip-state-process");

        return trade5min.union(accountDevice10min).union(refundRate1h).union(stateFeatures);
    }

    private static String getArg(String[] args, String key, String defaultValue) {
        String prefix = "--" + key + "=";
        for (String arg : args) {
            if (arg.startsWith(prefix)) {
                return arg.substring(prefix.length());
            }
        }
        return defaultValue;
    }
}
