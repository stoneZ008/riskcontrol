import React, { useState, useEffect } from 'react';
import { Table, Button, Space, Tag, message, Popconfirm } from 'antd';
import { PlusOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import dayjs from 'dayjs';
import { experimentApi } from '../../api/experiment';
import type { Experiment, ExperimentStatus } from '../../types';

const statusColorMap: Record<ExperimentStatus, string> = {
  DRAFT: 'default',
  RUNNING: 'processing',
  PAUSED: 'warning',
  COMPLETED: 'success',
};

const statusTextMap: Record<ExperimentStatus, string> = {
  DRAFT: '草稿',
  RUNNING: '进行中',
  PAUSED: '已暂停',
  COMPLETED: '已完成',
};

export default function ExperimentList() {
  const navigate = useNavigate();
  const [data, setData] = useState<Experiment[]>([]);
  const [loading, setLoading] = useState(false);
  const [messageApi, contextHolder] = message.useMessage();

  const loadData = async () => {
    setLoading(true);
    try {
      const res = await experimentApi.list();
      setData(res);
    } catch (e) {
      messageApi.error('加载实验列表失败');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  const handleStart = async (id: string) => {
    try {
      await experimentApi.start(id);
      messageApi.success('实验已启动');
      loadData();
    } catch (e) {
      messageApi.error('启动实验失败');
    }
  };

  const handlePause = async (id: string) => {
    try {
      await experimentApi.pause(id);
      messageApi.success('实验已暂停');
      loadData();
    } catch (e) {
      messageApi.error('暂停实验失败');
    }
  };

  const handleComplete = async (id: string) => {
    try {
      await experimentApi.complete(id);
      messageApi.success('实验已完成');
      loadData();
    } catch (e) {
      messageApi.error('完成实验失败');
    }
  };

  const columns = [
    { title: '实验ID', dataIndex: 'experimentId', key: 'experimentId' },
    { title: '名称', dataIndex: 'name', key: 'name' },
    { title: '策略ID', dataIndex: 'strategyId', key: 'strategyId' },
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      render: (s: ExperimentStatus) => (
        <Tag color={statusColorMap[s]}>{statusTextMap[s]}</Tag>
      ),
    },
    {
      title: '流量占比',
      dataIndex: 'trafficPercentage',
      key: 'trafficPercentage',
      render: (v: number) => `${v}%`,
    },
    {
      title: '变体数量',
      key: 'variantCount',
      render: (_: unknown, record: Experiment) => record.variants?.length ?? 0,
    },
    {
      title: '开始时间',
      dataIndex: 'startTime',
      key: 'startTime',
      render: (v?: string) => (v ? dayjs(v).format('YYYY-MM-DD HH:mm:ss') : '-'),
    },
    {
      title: '结束时间',
      dataIndex: 'endTime',
      key: 'endTime',
      render: (v?: string) => (v ? dayjs(v).format('YYYY-MM-DD HH:mm:ss') : '-'),
    },
    {
      title: '操作',
      key: 'action',
      render: (_: unknown, record: Experiment) => (
        <Space>
          <Button
            type="link"
            size="small"
            onClick={() => navigate(`/experiments/${record.experimentId}/report`)}
          >
            报告
          </Button>
          {record.status === 'DRAFT' && (
            <Popconfirm title="确认启动该实验?" onConfirm={() => handleStart(record.experimentId)}>
              <Button type="link" size="small">启动</Button>
            </Popconfirm>
          )}
          {record.status === 'RUNNING' && (
            <Popconfirm title="确认暂停该实验?" onConfirm={() => handlePause(record.experimentId)}>
              <Button type="link" size="small">暂停</Button>
            </Popconfirm>
          )}
          {(record.status === 'RUNNING' || record.status === 'PAUSED') && (
            <Popconfirm title="确认完成该实验?" onConfirm={() => handleComplete(record.experimentId)}>
              <Button type="link" size="small">完成</Button>
            </Popconfirm>
          )}
        </Space>
      ),
    },
  ];

  return (
    <div>
      {contextHolder}
      <div style={{ marginBottom: 16, display: 'flex', justifyContent: 'flex-end' }}>
        <Button type="primary" icon={<PlusOutlined />} onClick={() => navigate('/experiments/new')}>
          新建实验
        </Button>
      </div>

      <Table
        rowKey="experimentId"
        columns={columns}
        dataSource={data}
        loading={loading}
        pagination={{ pageSize: 10 }}
      />
    </div>
  );
}
