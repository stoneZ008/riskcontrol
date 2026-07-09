package com.riskcontrol.ruleengine.hotreload;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

@Slf4j
@Component
public class LocalConfigCenter implements ConfigCenterInterface {

    private final List<Consumer<RuleChangeEvent>> listeners = new CopyOnWriteArrayList<>();

    @Override
    public void publishChange(String ruleId, RuleChangeEvent event) {
        log.info("Local config center publish: ruleId={}, type={}", ruleId, event.getChangeType());
        for (Consumer<RuleChangeEvent> listener : listeners) {
            try {
                listener.accept(event);
            } catch (Exception e) {
                log.error("Config center listener error", e);
            }
        }
    }

    @Override
    public void subscribe(Consumer<RuleChangeEvent> listener) {
        listeners.add(listener);
        log.info("Config center listener added, total: {}", listeners.size());
    }

    @Override
    public String getName() {
        return "Local";
    }
}
