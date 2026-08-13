import React, { useState, useEffect } from 'react';
import { Table, Button, Modal, Form, Input, InputNumber, Select, Space, Tag, Progress, message, Popconfirm } from 'antd';
import { PlusOutlined, SearchOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import dayjs from 'dayjs';
import { grayApi } from '../../api/gray';
import type { GrayRelease, GrayStatus, GrayType } from '../../types';

const { TextArea } = Input;

const statusColorMap: Record<GrayStatus, string> = {
  PENDING: 'default',
  RUNNING: 'processing',
  COMPLETED: 'success',
  ROLLED_BACK: 'error',
};

const statusTextMap: Record<GrayStatus, string> = {
  PENDING: '待开始',
  RUNNING: '进行中',
  COMPLETED: '已完成',
  ROLLED_BACK: '已回滚',
};

export default function GrayList() {
  const navigate = useNavigate();
  const [form] = Form.useForm();
  const [data, setData] = useState<GrayRelease[]>([]);
  const [loading, setLoading] = useState(false);
  const [searchStrategyId, setSearchStrategyId] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [messageApi, contextHolder] = message.useMessage();

  const loadData = async (strategyId: string) => {
    setLoading(true);
    try {
      const res = await grayApi.list(strategyId);
      setData(res);
    } catch (e) {
      messageApi.error('加载灰度列表失败');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData('');
  }, []);

  const handleSearch = () => {
    loadData(searchStrategyId);
  };

  const handleStart = async () => {
    try {
      const values = await form.validateFields();
      setSubmitting(true);
      await grayApi.start({
        strategyId: values.strategyId,
        fromVersion: values.fromVersion,
        toVersion: values.toVersion,
        grayType: values.grayType,
        grayPercent: values.grayPercent,
        grayRules: values.grayRules,
      });
      messageApi.success('灰度已启动');
      setModalOpen(false);
      form.resetFields();
      loadData(searchStrategyId);
    } catch (e) {
      if (e instanceof Error && e.message) {
        // validation error, ignore
      } else {
        messageApi.error('启动灰度失败');
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleComplete = async (grayId: string) => {
    try {
      await grayApi.complete(grayId);
      messageApi.success('灰度已完成');
      loadData(searchStrategyId);
    } catch (e) {
      messageApi.error('完成灰度失败');
    }
  };

  const handleRollback = async (grayId: string) => {
    try {
      await grayApi.rollback(grayId);
      messageApi.success('灰度已回滚');
      loadData(searchStrategyId);
    } catch (e) {
      messageApi.error('回滚灰度失败');
    }
  };

  const columns = [
    { title: '灰度ID', dataIndex: 'grayId', key: 'grayId' },
    { title: '策略ID', dataIndex: 'strategyId', key: 'strategyId' },
    { title: '原版本', dataIndex: 'fromVersion', key: 'fromVersion' },
    { title: '新版本', dataIndex: 'toVersion', key: 'toVersion' },
    {
      title: '灰度类型',
      dataIndex: 'grayType',
      key: 'grayType',
      render: (t: GrayType) => (t === 'PERCENTAGE' ? '按比例' : '按特征'),
    },
    {
      title: '灰度比例',
      dataIndex: 'grayPercent',
      key: 'grayPercent',
      render: (v: number) => <Progress percent={v} size="small" />,
    },
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      render: (s: GrayStatus) => (
        <Tag color={statusColorMap[s]}>{statusTextMap[s]}</Tag>
      ),
    },
    {
      title: '开始时间',
      dataIndex: 'startedAt',
      key: 'startedAt',
      render: (v?: string) => (v ? dayjs(v).format('YYYY-MM-DD HH:mm:ss') : '-'),
    },
    {
      title: '操作',
      key: 'action',
      render: (_: unknown, record: GrayRelease) => (
        <Space>
          <Button type="link" size="small" onClick={() => navigate(`/gray/${record.grayId}`)}>
            监控
          </Button>
          {record.status === 'RUNNING' && (
            <Popconfirm title="确认完成该灰度?" onConfirm={() => handleComplete(record.grayId)}>
              <Button type="link" size="small">完成</Button>
            </Popconfirm>
          )}
          {record.status === 'RUNNING' && (
            <Popconfirm title="确认回滚该灰度?" onConfirm={() => handleRollback(record.grayId)}>
              <Button type="link" size="small" danger>回滚</Button>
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
        <Space>
          <Input
            placeholder="输入策略ID搜索"
            value={searchStrategyId}
            onChange={(e) => setSearchStrategyId(e.target.value)}
            onPressEnter={handleSearch}
            style={{ width: 240 }}
            prefix={<SearchOutlined />}
            allowClear
          />
          <Button type="primary" onClick={handleSearch}>搜索</Button>
        </Space>
        <Button type="primary" icon={<PlusOutlined />} onClick={() => setModalOpen(true)}>
          启动灰度
        </Button>
      </div>

      <Table
        rowKey="grayId"
        columns={columns}
        dataSource={data}
        loading={loading}
        pagination={{ pageSize: 10 }}
      />

      <Modal
        title="启动灰度"
        open={modalOpen}
        onOk={handleStart}
        onCancel={() => {
          setModalOpen(false);
          form.resetFields();
        }}
        confirmLoading={submitting}
        okText="启动"
        cancelText="取消"
        destroyOnClose
      >
        <Form form={form} layout="vertical" initialValues={{ grayType: 'PERCENTAGE', grayPercent: 10 }}>
          <Form.Item name="strategyId" label="策略ID" rules={[{ required: true, message: '请输入策略ID' }]}>
            <Input placeholder="请输入策略ID" />
          </Form.Item>
          <Form.Item name="fromVersion" label="原版本" rules={[{ required: true, message: '请输入原版本' }]}>
            <InputNumber min={1} style={{ width: '100%' }} placeholder="原版本号" />
          </Form.Item>
          <Form.Item name="toVersion" label="新版本" rules={[{ required: true, message: '请输入新版本' }]}>
            <InputNumber min={1} style={{ width: '100%' }} placeholder="新版本号" />
          </Form.Item>
          <Form.Item name="grayType" label="灰度类型" rules={[{ required: true }]}>
            <Select
              options={[
                { value: 'PERCENTAGE', label: '按比例 (PERCENTAGE)' },
                { value: 'FEATURE', label: '按特征 (FEATURE)' },
              ]}
            />
          </Form.Item>
          <Form.Item name="grayPercent" label="灰度比例" rules={[{ required: true, message: '请输入灰度比例' }]}>
            <InputNumber min={0} max={100} style={{ width: '100%' }} placeholder="0-100" />
          </Form.Item>
          <Form.Item name="grayRules" label="灰度规则（可选）">
            <TextArea rows={3} placeholder="灰度规则，可选" />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
}
