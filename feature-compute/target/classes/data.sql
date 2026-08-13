INSERT INTO feature_template (template_code, template_name, template_type, description, event_type, attribute_schema, filter_schema, window_schema, config_template, status)
VALUES (
    'COUNT_ACCUMULATION',
    '次数累计模板',
    'COUNT_ACCUMULATION',
    '统计某主体在时间窗口内事件发生的次数。支持主属性、从属性维度分组，支持过滤条件。',
    'TRADE',
    '{"primaryKey":{"description":"主属性 - 特征归属的主体维度","required":true,"fieldType":"STRING","examples":["userId","deviceId","ipAddress"]},"secondaryKeys":{"description":"从属性 - 可选的维度分组","required":false,"maxCount":3,"fieldType":"STRING","examples":["merchantId","paymentMethod","deviceType"]}}',
    '{"description":"过滤条件 - 事件需满足的条件表达式","required":false,"expressionEngine":"Aviator","supportedOperators":[">","<"," >=","<=","==","!=","in","contains"],"logicOperators":["&&","||"],"examples":["amount > 100","status == ''SUCCESS'' && amount > 100"]}',
    '{"description":"时间窗口配置","windowType":["SLIDING","TUMBLING"],"maxWindowSeconds":2592000,"bucketGranularity":"auto"}',
    '{"timeWindow":3600,"windowType":"SLIDING","bucketGranularity":60}',
    1
);
