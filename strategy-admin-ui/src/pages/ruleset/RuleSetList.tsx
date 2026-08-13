import React, { useState, useEffect, useCallback } from 'react';
import { Table, Button, Space, Tag, Select, Popconfirm, message } from 'antd';
import { PlusOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import dayjs from 'dayjs';
import { ruleSetApi } from '../../api/ruleSet';
import type { RuleSet, RuleSetStatus } from '../../types';

const statusColorMap: Record<RuleSetStatus, string> = {
  DRAFT: 'default',
  ACTIVE: 'green',
  DISABLED: 'red',
};

const statusTextMap: Record<RuleSetStatus, string> = {
  DRAFT: '草稿',
  ACTIVE: '已启用',
  DISABLED: '已禁用',
};

const sceneOptions = [
  { value: '', label: '全部场景' },
  { value: 'TRADE', label: '交易' },
  { value: 'MARKETING', label: '营销' },
  { value: 'ACCOUNT', label: '账户' },
  { value: 'CONTENT', label: '内容' },
];

export default function RuleSetList() {
  const navigate = useNavigate();
  const [data, setData] = useState<RuleSet[]>([]);
  const [loading, setLoading] = useState(false);
  const [scene, setScene] = useState('');
  const [messageApi, contextHolder] = message.useMessage();

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const res = await ruleSetApi.list(scene || undefined);
      setData(res);
    } catch {
      messageApi.error('加载规则集列表失败');
    } finally {
      setLoading(false);
    }
  }, [scene, messageApi]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleDelete = async (ruleSetId: string) => {
    try {
      await ruleSetApi.delete(ruleSetId);
      messageApi.success('已禁用');
      loadData();
    } catch {
      messageApi.error('禁用失败');
    }
  };

  const handleActivate = async (ruleSetId: string) => {
    try {
      await ruleSetApi.activate(ruleSetId);
      messageApi.success('已启用');
      loadData();
    } catch {
      messageApi.error('启用失败');
    }
  };

  const columns = [
    { title: '规则集ID', dataIndex: 'ruleSetId', key: 'ruleSetId' },
    { title: '名称', dataIndex: 'ruleSetName', key: 'ruleSetName' },
    { title: '场景', dataIndex: 'scene', key: 'scene' },
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      render: (s: RuleSetStatus) => <Tag color={statusColorMap[s]}>{statusTextMap[s]}</Tag>,
    },
    {
      title: '路由特征',
      key: 'routing',
      render: (_: unknown, record: RuleSet) =>
        record.routingFeature ? `${record.routingFeature} >= ${record.routingValue}` : '-',
    },
    { title: '创建人', dataIndex: 'createdBy', key: 'createdBy' },
    {
      title: '更新时间',
      dataIndex: 'updatedAt',
      key: 'updatedAt',
      render: (v?: string) => (v ? dayjs(v).format('YYYY-MM-DD HH:mm') : '-'),
    },
    {
      title: '操作',
      key: 'action',
      render: (_: unknown, record: RuleSet) => (
        <Space>
          <Button type="link" size="small" onClick={() => navigate(`/rule-sets/${record.ruleSetId}/edit`)}>
            编辑
          </Button>
          {record.status === 'DRAFT' && (
            <Popconfirm title="确认启用该规则集?" onConfirm={() => handleActivate(record.ruleSetId)}>
              <Button type="link" size="small">启用</Button>
            </Popconfirm>
          )}
          {record.status !== 'DISABLED' && (
            <Popconfirm title="确认禁用该规则集?" onConfirm={() => handleDelete(record.ruleSetId)}>
              <Button type="link" size="small" danger>禁用</Button>
            </Popconfirm>
          )}
        </Space>
      ),
    },
  ];

  return (
    <div>
      {contextHolder}
      <div style={{ marginBottom: 16, display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <Select
          value={scene}
          onChange={setScene}
          options={sceneOptions}
          style={{ width: 200 }}
        />
        <Button type="primary" icon={<PlusOutlined />} onClick={() => navigate('/rule-sets/new')}>
          新建规则集
        </Button>
      </div>
      <Table
        rowKey="ruleSetId"
        columns={columns}
        dataSource={data}
        loading={loading}
        pagination={{ pageSize: 10 }}
      />
    </div>
  );
}
