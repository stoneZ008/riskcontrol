import React, { useState, useEffect, useCallback } from 'react';
import { Card, Table, Button, Space, Tag, Timeline, Modal, Select, message } from 'antd';
import { ArrowLeftOutlined } from '@ant-design/icons';
import { useNavigate, useParams } from 'react-router-dom';
import dayjs from 'dayjs';
import { versionApi } from '../../api/strategy';
import { strategyApi } from '../../api/strategy';
import type { StrategyVersion, AuditLog } from '../../types';

const actionColorMap: Record<string, string> = {
  CREATE: 'blue',
  UPDATE: 'orange',
  PUBLISH: 'green',
  ROLLBACK: 'red',
  ARCHIVE: 'gray',
  GRAY_START: 'gold',
  GRAY_COMPLETE: 'green',
  GRAY_ROLLBACK: 'red',
};

export default function VersionHistory() {
  const navigate = useNavigate();
  const { strategyId } = useParams();
  const [versions, setVersions] = useState<StrategyVersion[]>([]);
  const [audits, setAudits] = useState<AuditLog[]>([]);
  const [loading, setLoading] = useState(false);
  const [diffModalOpen, setDiffModalOpen] = useState(false);
  const [v1, setV1] = useState<number | undefined>();
  const [v2, setV2] = useState<number | undefined>();
  const [messageApi, contextHolder] = message.useMessage();

  const loadData = useCallback(async () => {
    if (!strategyId) return;
    setLoading(true);
    try {
      const [vList, aList] = await Promise.all([
        versionApi.list(strategyId),
        versionApi.audit(strategyId),
      ]);
      setVersions(vList);
      setAudits(aList);
    } catch {
      messageApi.error('加载版本历史失败');
    } finally {
      setLoading(false);
    }
  }, [strategyId, messageApi]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleRollback = async (version: number) => {
    try {
      await strategyApi.rollback(strategyId!, version);
      messageApi.success('回滚成功');
      loadData();
    } catch {
      messageApi.error('回滚失败');
    }
  };

  const handleDiff = () => {
    if (v1 == null || v2 == null) {
      messageApi.warning('请选择两个版本');
      return;
    }
    navigate(`/versions/${strategyId}/diff/${v1}/${v2}`);
  };

  const versionColumns = [
    { title: '版本号', dataIndex: 'version', key: 'version', render: (v: number) => <Tag color="blue">v{v}</Tag> },
    { title: '变更说明', dataIndex: 'changeDescription', key: 'changeDescription', render: (v: string) => v || '-' },
    { title: '发布人', dataIndex: 'createdBy', key: 'createdBy' },
    {
      title: '发布时间',
      dataIndex: 'createdAt',
      key: 'createdAt',
      render: (v?: string) => (v ? dayjs(v).format('YYYY-MM-DD HH:mm:ss') : '-'),
    },
    {
      title: '操作',
      key: 'action',
      render: (_: unknown, record: StrategyVersion) => (
        <Space>
          <Button type="link" size="small" onClick={() => {
            setV1(record.version);
            setV2(undefined);
            setDiffModalOpen(true);
          }}>
            版本对比
          </Button>
          <Button type="link" size="small" danger onClick={() => handleRollback(record.version)}>
            回滚到此版本
          </Button>
        </Space>
      ),
    },
  ];

  return (
    <div>
      {contextHolder}
      <Button icon={<ArrowLeftOutlined />} onClick={() => navigate('/strategies')} style={{ marginBottom: 16 }}>
        返回列表
      </Button>

      <Space style={{ marginBottom: 16 }}>
        <span style={{ fontWeight: 500 }}>策略ID: {strategyId}</span>
        <Button onClick={() => setDiffModalOpen(true)}>版本对比</Button>
      </Space>

      <Card title="版本历史" loading={loading}>
        <Table
          rowKey="version"
          columns={versionColumns}
          dataSource={versions}
          pagination={false}
          size="small"
        />
      </Card>

      <Card title="审计日志" style={{ marginTop: 16 }} loading={loading}>
        <Timeline
          items={audits.map((a) => ({
            color: actionColorMap[a.action] || 'gray',
            children: (
              <div>
                <Space>
                  <Tag color={actionColorMap[a.action] || 'default'}>{a.action}</Tag>
                  <span style={{ fontWeight: 500 }}>{a.operator}</span>
                  {a.fromVersion != null && a.toVersion != null && (
                    <span>v{a.fromVersion} → v{a.toVersion}</span>
                  )}
                </Space>
                {a.detail && <div style={{ color: '#666', fontSize: 13, marginTop: 4 }}>{a.detail}</div>}
                <div style={{ color: '#999', fontSize: 12, marginTop: 2 }}>
                  {a.createdAt ? dayjs(a.createdAt).format('YYYY-MM-DD HH:mm:ss') : '-'}
                </div>
              </div>
            ),
          }))}
        />
      </Card>

      <Modal
        title="版本对比"
        open={diffModalOpen}
        onOk={handleDiff}
        onCancel={() => setDiffModalOpen(false)}
        okText="对比"
        cancelText="取消"
      >
        <Space>
          <Select
            placeholder="选择版本1"
            value={v1}
            onChange={setV1}
            style={{ width: 150 }}
            options={versions.map((v) => ({ value: v.version, label: `v${v.version}` }))}
          />
          <span>→</span>
          <Select
            placeholder="选择版本2"
            value={v2}
            onChange={setV2}
            style={{ width: 150 }}
            options={versions.map((v) => ({ value: v.version, label: `v${v.version}` }))}
          />
        </Space>
      </Modal>
    </div>
  );
}
