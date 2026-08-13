import React, { useState, useEffect, useCallback } from 'react';
import { Table, Button, Space, Tag, Input, Select, Popconfirm, message } from 'antd';
import { PlusOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import dayjs from 'dayjs';
import { strategyApi } from '../../api/strategy';
import type { Strategy, StrategyStatus } from '../../types';

const statusColorMap: Record<StrategyStatus, string> = {
  DRAFT: 'default',
  PUBLISHED: 'green',
  GRAY: 'orange',
  ARCHIVED: 'gray',
};

const statusTextMap: Record<StrategyStatus, string> = {
  DRAFT: '草稿',
  PUBLISHED: '已发布',
  GRAY: '灰度中',
  ARCHIVED: '已归档',
};

const sceneOptions = [
  { value: '', label: '全部场景' },
  { value: 'TRADE', label: '交易' },
  { value: 'MARKETING', label: '营销' },
  { value: 'ACCOUNT', label: '账户' },
  { value: 'CONTENT', label: '内容' },
];

export default function StrategyList() {
  const navigate = useNavigate();
  const [data, setData] = useState<Strategy[]>([]);
  const [loading, setLoading] = useState(false);
  const [scene, setScene] = useState('');
  const [messageApi, contextHolder] = message.useMessage();

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const res = await strategyApi.list(scene || undefined);
      setData(res);
    } catch {
      messageApi.error('加载策略列表失败');
    } finally {
      setLoading(false);
    }
  }, [scene, messageApi]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handlePublish = async (strategyId: string) => {
    try {
      await strategyApi.publish(strategyId);
      messageApi.success('发布成功');
      loadData();
    } catch {
      messageApi.error('发布失败');
    }
  };

  const handleArchive = async (strategyId: string) => {
    try {
      await strategyApi.archive(strategyId);
      messageApi.success('已归档');
      loadData();
    } catch {
      messageApi.error('归档失败');
    }
  };

  const columns = [
    { title: '策略ID', dataIndex: 'strategyId', key: 'strategyId' },
    { title: '名称', dataIndex: 'name', key: 'name' },
    { title: '场景', dataIndex: 'scene', key: 'scene' },
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      render: (s: StrategyStatus) => <Tag color={statusColorMap[s]}>{statusTextMap[s]}</Tag>,
    },
    { title: '当前版本', dataIndex: 'currentVersion', key: 'currentVersion' },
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
      render: (_: unknown, record: Strategy) => (
        <Space>
          <Button type="link" size="small" onClick={() => navigate(`/strategies/${record.strategyId}/edit`)}>
            编辑
          </Button>
          <Button type="link" size="small" onClick={() => navigate(`/versions/${record.strategyId}`)}>
            版本
          </Button>
          {record.status !== 'ARCHIVED' && (
            <Popconfirm title="确认发布该策略?" onConfirm={() => handlePublish(record.strategyId)}>
              <Button type="link" size="small">发布</Button>
            </Popconfirm>
          )}
          {record.status !== 'ARCHIVED' && (
            <Popconfirm title="确认归档该策略?" onConfirm={() => handleArchive(record.strategyId)}>
              <Button type="link" size="small" danger>归档</Button>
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
        <Button type="primary" icon={<PlusOutlined />} onClick={() => navigate('/strategies/new')}>
          新建策略
        </Button>
      </div>
      <Table
        rowKey="strategyId"
        columns={columns}
        dataSource={data}
        loading={loading}
        pagination={{ pageSize: 10 }}
      />
    </div>
  );
}
