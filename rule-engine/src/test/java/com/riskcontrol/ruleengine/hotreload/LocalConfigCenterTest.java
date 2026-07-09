package com.riskcontrol.ruleengine.hotreload;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class LocalConfigCenterTest {

    private LocalConfigCenter configCenter;

    @BeforeEach
    void setup() {
        configCenter = new LocalConfigCenter();
    }

    @Nested
    @DisplayName("发布订阅")
    class PublishSubscribeTest {

        @Test
        @DisplayName("订阅后能收到发布的事件")
        void testSubscribeAndPublish() {
            AtomicInteger received = new AtomicInteger(0);
            configCenter.subscribe(event -> received.incrementAndGet());

            configCenter.publishChange("R1", new RuleChangeEvent(
                    "R1", RuleChangeEvent.ChangeType.UPDATE, 1, 2, "tester"));

            assertEquals(1, received.get());
        }

        @Test
        @DisplayName("多个订阅者都能收到事件")
        void testMultipleSubscribers() {
            AtomicInteger count1 = new AtomicInteger(0);
            AtomicInteger count2 = new AtomicInteger(0);

            configCenter.subscribe(event -> count1.incrementAndGet());
            configCenter.subscribe(event -> count2.incrementAndGet());

            configCenter.publishChange("R1", new RuleChangeEvent(
                    "R1", RuleChangeEvent.ChangeType.PUBLISH, 1, 1, "tester"));

            assertEquals(1, count1.get());
            assertEquals(1, count2.get());
        }

        @Test
        @DisplayName("无订阅者时发布不抛异常")
        void testPublishWithoutSubscribers() {
            assertDoesNotThrow(() -> configCenter.publishChange("R1", new RuleChangeEvent(
                    "R1", RuleChangeEvent.ChangeType.DELETE, 1, 0, "tester")));
        }

        @Test
        @DisplayName("订阅者抛异常不影响其他订阅者")
        void testSubscriberExceptionDoesNotAffectOthers() {
            AtomicInteger count = new AtomicInteger(0);

            configCenter.subscribe(event -> { throw new RuntimeException("boom"); });
            configCenter.subscribe(event -> count.incrementAndGet());

            configCenter.publishChange("R1", new RuleChangeEvent(
                    "R1", RuleChangeEvent.ChangeType.UPDATE, 1, 2, "tester"));

            assertEquals(1, count.get());
        }
    }

    @Nested
    @DisplayName("getName()")
    class GetNameTest {

        @Test
        @DisplayName("返回Local")
        void testGetName() {
            assertEquals("Local", configCenter.getName());
        }
    }

    @Nested
    @DisplayName("线程安全")
    class ThreadSafetyTest {

        @Test
        @DisplayName("并发订阅和发布不抛异常")
        void testConcurrentSubscribeAndPublish() throws InterruptedException {
            int threadCount = 20;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch latch = new CountDownLatch(threadCount);
            AtomicInteger totalReceived = new AtomicInteger(0);

            for (int i = 0; i < threadCount / 2; i++) {
                final int idx = i;
                executor.submit(() -> {
                    try {
                        configCenter.subscribe(event -> totalReceived.incrementAndGet());
                        latch.countDown();
                    } finally {
                        latch.countDown();
                    }
                });
            }

            for (int i = 0; i < threadCount / 2; i++) {
                final int idx = i;
                executor.submit(() -> {
                    try {
                        configCenter.publishChange("R" + idx, new RuleChangeEvent(
                                "R" + idx, RuleChangeEvent.ChangeType.UPDATE, 1, 2, "tester"));
                        latch.countDown();
                    } finally {
                        latch.countDown();
                    }
                });
            }

            assertTrue(latch.await(5, TimeUnit.SECONDS));
            executor.shutdown();
        }
    }
}
