import React, { useState, useEffect } from 'react';
import { Card, Button, Space, Tag, List, Spin, message } from 'antd';
import { ArrowLeftOutlined } from '@ant-design/icons';
import { useNavigate, useParams } from 'react-router-dom';
import { versionApi } from '../../api/strategy';
import type { StrategyDiff, DiffChange } from '../../types';

const changeColorMap: Record<string, string> = {
  NODE_ADDED: 'green',
  NODE_REMOVED: 'red',
  NODE_CONFIG_CHANGED: 'orange',
  NODE_TYPE_CHANGED: 'purple',
  EDGE_ADDED: 'blue',
  EDGE_REMOVED: 'red',
};

export default function VersionDiff() {
  const navigate = useNavigate();
  const { strategyId, v1, v2 } = useParams();
  const [diff, setDiff] = useState<StrategyDiff | null>(null);
  const [loading, setLoading] = useState(false);
  const [messageApi, contextHolder] = message.useMessage();

  useEffect(() => {
    if (!strategyId || !v1 || !v2) return;
    setLoading(true);
    versionApi
      .diff(strategyId, Number(v1), Number(v2))
      .then(setDiff)
      .catch(() => messageApi.error('加载版本对比失败'))
      .finally(() => setLoading(false));
  }, [strategyId, v1, v2, messageApi]);

  return (
    <div>
      {contextHolder}
      <Button icon={<ArrowLeftOutlined />} onClick={() => navigate(`/versions/${strategyId}`)} style={{ marginBottom: 16 }}>
        返回版本历史
      </Button>

      <Card
        title={
          <Space>
            <span>策略: {strategyId}</span>
            <Tag color="blue">v{v1}</Tag>
            <span>→</span>
            <Tag color="green">v{v2}</Tag>
          </Space>
        }
        loading={loading}
      >
        {diff && (
          <List
            dataSource={diff.changes}
            renderItem={(change: DiffChange) => (
              <List.Item>
                <Space align="start">
                  <Tag color={changeColorMap[change.type] || 'default'}>{change.type}</Tag>
                  <span>{change.detail}</span>
                  {change.nodeId && <Tag>{change.nodeId}</Tag>}
                </Space>
                {(change.oldConfig || change.newConfig) && (
                  <div style={{ marginTop: 8, display: 'flex', gap: 16 }}>
                    {change.oldConfig && (
                      <div style={{ flex: 1 }}>
                        <div style={{ color: '#999', fontSize: 12 }}>旧配置:</div>
                        <pre style={{ background: '#fff5f5', padding: 8, borderRadius: 4, fontSize: 12 }}>
                          {change.oldConfig}
                        </pre>
                      </div>
                    )}
                    {change.newConfig && (
                      <div style={{ flex: 1 }}>
                        <div style={{ color: '#999', fontSize: 12 }}>新配置:</div>
                        <pre style={{ background: '#f0fff0', padding: 8, borderRadius: 4, fontSize: 12 }}>
                          {change.newConfig}
                        </pre>
                      </div>
                    )}
                  </div>
                )}
              </List.Item>
            )}
            locale={{ emptyText: '无差异变更' }}
          />
        )}
      </Card>
    </div>
  );
}
