package com.riskcontrol.feature.sink;

import com.riskcontrol.feature.model.FeatureResult;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.sink.RichSinkFunction;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.Pipeline;
import redis.clients.jedis.params.SetParams;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class RedisFeatureSink extends RichSinkFunction<FeatureResult> {

    private static final long serialVersionUID = 1L;

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(RedisFeatureSink.class);

    private final String redisHost;
    private final int redisPort;
    private final String redisPassword;
    private final int batchCount;
    private final long batchIntervalMs;
    private final int ttlSeconds;

    private transient Jedis jedis;
    private transient Pipeline pipeline;
    private transient int pendingCount;
    private transient long lastFlushTime;

    public RedisFeatureSink(String redisHost, int redisPort, String redisPassword,
                            int batchCount, long batchIntervalMs, int ttlSeconds) {
        this.redisHost = redisHost;
        this.redisPort = redisPort;
        this.redisPassword = redisPassword;
        this.batchCount = batchCount;
        this.batchIntervalMs = batchIntervalMs;
        this.ttlSeconds = ttlSeconds;
    }

    @Override
    public void open(Configuration parameters) {
        jedis = new Jedis(redisHost, redisPort);
        if (redisPassword != null && !redisPassword.isEmpty()) {
            jedis.auth(redisPassword);
        }
        pipeline = jedis.pipelined();
        pendingCount = 0;
        lastFlushTime = System.currentTimeMillis();
        log.info("RedisFeatureSink initialized: {}:{}, batchCount={}, batchIntervalMs={}ms, ttl={}s",
                redisHost, redisPort, batchCount, batchIntervalMs, ttlSeconds);
    }

    @Override
    public void invoke(FeatureResult result, Context context) {
        String redisKey = result.getRedisKey();
        Map<String, String> features = result.getFeatures();

        if (features == null || features.isEmpty()) {
            return;
        }

        SetParams params = SetParams.setParams().ex(ttlSeconds);
        for (Map.Entry<String, String> entry : features.entrySet()) {
            String fieldKey = redisKey + ":" + entry.getKey();
            pipeline.set(fieldKey, entry.getValue(), params);
            pendingCount++;
        }

        if (pendingCount >= batchCount || (System.currentTimeMillis() - lastFlushTime) >= batchIntervalMs) {
            flush();
        }
    }

    private void flush() {
        if (pendingCount > 0) {
            try {
                pipeline.sync();
                log.debug("Flushed {} Redis commands", pendingCount);
            } catch (Exception e) {
                log.error("Failed to flush Redis pipeline", e);
            }
            pendingCount = 0;
            lastFlushTime = System.currentTimeMillis();
            pipeline = jedis.pipelined();
        }
    }

    @Override
    public void close() {
        flush();
        if (jedis != null) {
            jedis.close();
        }
    }
}
