import React, { useState, useEffect } from 'react';
import { Card, Button, Descriptions, Tag, Table, message } from 'antd';
import { ArrowLeftOutlined } from '@ant-design/icons';
import { useParams, useNavigate } from 'react-router-dom';
import dayjs from 'dayjs';
import { experimentApi } from '../../api/experiment';
import type { ExperimentReport, VariantReport } from '../../types';

const statusColorMap: Record<string, string> = {
  DRAFT: 'default',
  RUNNING: 'processing',
  PAUSED: 'warning',
  COMPLETED: 'success',
};

export default function ExperimentReportPage() {
  const { experimentId } = useParams<{ experimentId: string }>();
  const navigate = useNavigate();
  const [data, setData] = useState<ExperimentReport | null>(null);
  const [loading, setLoading] = useState(false);
  const [messageApi, contextHolder] = message.useMessage();

  const loadData = async () => {
    if (!experimentId) return;
    setLoading(true);
    try {
      const res = await experimentApi.report(experimentId);
      setData(res);
    } catch (e) {
      messageApi.error('加载实验报告失败');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, [experimentId]);

  const variantColumns = [
    { title: '变体名称', dataIndex: 'name', key: 'name' },
    { title: '策略版本', dataIndex: 'strategyVersion', key: 'strategyVersion' },
    {
      title: '样本数',
      dataIndex: 'sampleCount',
      key: 'sampleCount',
    },
    {
      title: '拦截率(%)',
      key: 'blockRate',
      render: (_: unknown, r: VariantReport) => r.metrics.blockRate.toFixed(2),
    },
    {
      title: '人审率(%)',
      key: 'reviewRate',
      render: (_: unknown, r: VariantReport) => r.metrics.reviewRate.toFixed(2),
    },
    {
      title: '放行率(%)',
      key: 'passRate',
      render: (_: unknown, r: VariantReport) => r.metrics.passRate.toFixed(2),
    },
    {
      title: '误杀率(%)',
      key: 'falsePositiveRate',
      render: (_: unknown, r: VariantReport) => r.metrics.falsePositiveRate.toFixed(2),
    },
    {
      title: '平均延迟(ms)',
      key: 'avgLatencyMs',
      render: (_: unknown, r: VariantReport) => r.metrics.avgLatencyMs.toFixed(2),
    },
  ];

  return (
    <div>
      {contextHolder}
      <div style={{ marginBottom: 16 }}>
        <Button icon={<ArrowLeftOutlined />} onClick={() => navigate('/experiments')}>返回</Button>
      </div>

      <Card title="实验信息" loading={loading} style={{ marginBottom: 16 }}>
        {data && (
          <Descriptions column={2} bordered>
            <Descriptions.Item label="实验名称">{data.name}</Descriptions.Item>
            <Descriptions.Item label="状态">
              <Tag color={statusColorMap[data.status] || 'default'}>{data.status}</Tag>
            </Descriptions.Item>
            <Descriptions.Item label="开始时间">
              {data.startedAt ? dayjs(data.startedAt).format('YYYY-MM-DD HH:mm:ss') : '-'}
            </Descriptions.Item>
            <Descriptions.Item label="持续时间">{data.duration || '-'}</Descriptions.Item>
          </Descriptions>
        )}
      </Card>

      <Card title="变体对比" loading={loading} style={{ marginBottom: 16 }}>
        <Table
          rowKey="name"
          columns={variantColumns}
          dataSource={data?.variants || []}
          pagination={false}
        />
      </Card>

      {data?.significanceTest && (
        <Card title="显著性检验结果" loading={loading}>
          <Descriptions column={2} bordered>
            <Descriptions.Item label="指标">{data.significanceTest.metric}</Descriptions.Item>
            <Descriptions.Item label="P值">
              {data.significanceTest.pValue.toFixed(4)}
            </Descriptions.Item>
            <Descriptions.Item label="是否显著">
              <Tag color={data.significanceTest.isSignificant ? 'success' : 'default'}>
                {data.significanceTest.isSignificant ? '显著' : '不显著'}
              </Tag>
            </Descriptions.Item>
            <Descriptions.Item label="提升">{data.significanceTest.improvement}</Descriptions.Item>
            <Descriptions.Item label="置信水平" span={2}>
              {(data.significanceTest.confidenceLevel * 100).toFixed(0)}%
            </Descriptions.Item>
          </Descriptions>
        </Card>
      )}
    </div>
  );
}
