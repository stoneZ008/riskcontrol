package com.riskcontrol.feature.template;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class TemplateRegistry {

    private final Map<com.riskcontrol.feature.model.TemplateType, TemplateHandler<?>> handlerMap
            = new ConcurrentHashMap<>();

    @Autowired
    public TemplateRegistry(List<TemplateHandler<?>> handlers) {
        for (TemplateHandler<?> handler : handlers) {
            handlerMap.put(handler.getType(), handler);
        }
    }

    @SuppressWarnings("unchecked")
    public <T extends TemplateConfig> TemplateHandler<T> getHandler(
            com.riskcontrol.feature.model.TemplateType type) {
        TemplateHandler<?> handler = handlerMap.get(type);
        if (handler == null) {
            throw new IllegalStateException("未注册的模板类型: " + type);
        }
        return (TemplateHandler<T>) handler;
    }
}
