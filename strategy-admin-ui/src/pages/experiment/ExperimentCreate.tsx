import React, { useState } from 'react';
import { Card, Form, Input, InputNumber, Button, DatePicker, Space, Table, Checkbox, message, Alert } from 'antd';
import { PlusOutlined, DeleteOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import type dayjs from 'dayjs';
import { experimentApi } from '../../api/experiment';
import type { Experiment, ExperimentVariant } from '../../types';

const { TextArea } = Input;

interface VariantRow extends ExperimentVariant {
  key: string;
}

export default function ExperimentCreate() {
  const navigate = useNavigate();
  const [form] = Form.useForm();
  const [variants, setVariants] = useState<VariantRow[]>([
    { key: '1', name: '对照组', strategyVersion: 1, trafficSplit: 50, isControl: true },
    { key: '2', name: '实验组', strategyVersion: 2, trafficSplit: 50, isControl: false },
  ]);
  const [submitting, setSubmitting] = useState(false);
  const [messageApi, contextHolder] = message.useMessage();

  const totalSplit = variants.reduce((sum, v) => sum + (v.trafficSplit || 0), 0);

  const updateVariant = (key: string, field: keyof VariantRow, value: unknown) => {
    setVariants((prev) =>
      prev.map((v) => (v.key === key ? { ...v, [field]: value } : v))
    );
  };

  const addVariant = () => {
    setVariants((prev) => [
      ...prev,
      {
        key: Date.now().toString(),
        name: '',
        strategyVersion: 1,
        trafficSplit: 0,
        isControl: false,
      },
    ]);
  };

  const removeVariant = (key: string) => {
    setVariants((prev) => prev.filter((v) => v.key !== key));
  };

  const handleCreate = async () => {
    try {
      const values = await form.validateFields();
      if (totalSplit !== 100) {
        messageApi.error('变体流量分配总和必须为100');
        return;
      }
      if (variants.length === 0) {
        messageApi.error('请至少添加一个变体');
        return;
      }
      const payload: Experiment = {
        experimentId: values.experimentId,
        name: values.name,
        strategyId: values.strategyId,
        description: values.description,
        trafficPercentage: values.trafficPercentage,
        status: 'DRAFT',
        startTime: values.startTime ? (values.startTime as dayjs.Dayjs).toISOString() : undefined,
        endTime: values.endTime ? (values.endTime as dayjs.Dayjs).toISOString() : undefined,
        variants: variants.map(({ key, ...rest }) => rest),
      };
      setSubmitting(true);
      await experimentApi.create(payload);
      messageApi.success('实验创建成功');
      navigate('/experiments');
    } catch (e) {
      if (e instanceof Error && e.message) {
        // validation error, ignore
      } else {
        messageApi.error('创建实验失败');
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleCancel = () => {
    navigate(-1);
  };

  const variantColumns = [
    {
      title: '变体名称',
      dataIndex: 'name',
      render: (_: unknown, record: VariantRow) => (
        <Input
          value={record.name}
          onChange={(e) => updateVariant(record.key, 'name', e.target.value)}
          placeholder="变体名称"
        />
      ),
    },
    {
      title: '策略版本',
      dataIndex: 'strategyVersion',
      render: (_: unknown, record: VariantRow) => (
        <InputNumber
          min={1}
          value={record.strategyVersion}
          onChange={(v) => updateVariant(record.key, 'strategyVersion', v ?? 1)}
          style={{ width: '100%' }}
        />
      ),
    },
    {
      title: '流量分配(%)',
      dataIndex: 'trafficSplit',
      render: (_: unknown, record: VariantRow) => (
        <InputNumber
          min={0}
          max={100}
          value={record.trafficSplit}
          onChange={(v) => updateVariant(record.key, 'trafficSplit', v ?? 0)}
          style={{ width: '100%' }}
        />
      ),
    },
    {
      title: '是否对照组',
      dataIndex: 'isControl',
      render: (_: unknown, record: VariantRow) => (
        <Checkbox
          checked={record.isControl}
          onChange={(e) => updateVariant(record.key, 'isControl', e.target.checked)}
        />
      ),
    },
    {
      title: '操作',
      key: 'action',
      render: (_: unknown, record: VariantRow) => (
        <Button
          type="link"
          danger
          icon={<DeleteOutlined />}
          onClick={() => removeVariant(record.key)}
        >
          删除
        </Button>
      ),
    },
  ];

  return (
    <div>
      {contextHolder}
      <Card title="新建实验">
        <Form form={form} layout="vertical" initialValues={{ trafficPercentage: 20 }}>
          <Form.Item name="experimentId" label="实验ID" rules={[{ required: true, message: '请输入实验ID' }]}>
            <Input placeholder="请输入实验ID" />
          </Form.Item>
          <Form.Item name="name" label="实验名称" rules={[{ required: true, message: '请输入实验名称' }]}>
            <Input placeholder="请输入实验名称" />
          </Form.Item>
          <Form.Item name="strategyId" label="策略ID" rules={[{ required: true, message: '请输入策略ID' }]}>
            <Input placeholder="请输入策略ID" />
          </Form.Item>
          <Form.Item name="description" label="实验描述">
            <TextArea rows={2} placeholder="实验描述" />
          </Form.Item>
          <Form.Item name="trafficPercentage" label="总流量占比(%)" rules={[{ required: true, message: '请输入流量占比' }]}>
            <InputNumber min={0} max={100} style={{ width: '100%' }} />
          </Form.Item>

          <Form.Item label="变体配置">
            <div style={{ marginBottom: 8 }}>
              <Space>
                <span>流量总和：{totalSplit}%</span>
                {totalSplit !== 100 && (
                  <Alert
                    type="warning"
                    message="流量分配总和必须为100"
                    showIcon
                    style={{ padding: '2px 8px' }}
                  />
                )}
              </Space>
            </div>
            <Table
              rowKey="key"
              columns={variantColumns}
              dataSource={variants}
              pagination={false}
              size="small"
            />
            <Button
              type="dashed"
              icon={<PlusOutlined />}
              onClick={addVariant}
              style={{ marginTop: 8, width: '100%' }}
            >
              添加变体
            </Button>
          </Form.Item>

          <Form.Item name="startTime" label="开始时间">
            <DatePicker showTime style={{ width: '100%' }} />
          </Form.Item>
          <Form.Item name="endTime" label="结束时间">
            <DatePicker showTime style={{ width: '100%' }} />
          </Form.Item>

          <Form.Item>
            <Space>
              <Button type="primary" loading={submitting} onClick={handleCreate}>
                创建
              </Button>
              <Button onClick={handleCancel}>取消</Button>
            </Space>
          </Form.Item>
        </Form>
      </Card>
    </div>
  );
}
