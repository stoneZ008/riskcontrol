import React, { useState, useEffect } from 'react';
import { Card, Button, Descriptions, Tag, Progress, Space, Modal, InputNumber, message, Popconfirm } from 'antd';
import { ArrowLeftOutlined } from '@ant-design/icons';
import { useParams, useNavigate } from 'react-router-dom';
import dayjs from 'dayjs';
import { grayApi } from '../../api/gray';
import type { GrayRelease, GrayStatus } from '../../types';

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

export default function GrayMonitor() {
  const { grayId } = useParams<{ grayId: string }>();
  const navigate = useNavigate();
  const [data, setData] = useState<GrayRelease | null>(null);
  const [loading, setLoading] = useState(false);
  const [adjustOpen, setAdjustOpen] = useState(false);
  const [adjusting, setAdjusting] = useState(false);
  const [newPercent, setNewPercent] = useState<number>(0);
  const [messageApi, contextHolder] = message.useMessage();

  const loadData = async () => {
    if (!grayId) return;
    setLoading(true);
    try {
      const res = await grayApi.get(grayId);
      setData(res);
      setNewPercent(res.grayPercent);
    } catch (e) {
      messageApi.error('加载灰度详情失败');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, [grayId]);

  const handleAdjust = async () => {
    if (!grayId) return;
    setAdjusting(true);
    try {
      await grayApi.adjust(grayId, newPercent);
      messageApi.success('灰度比例已调整');
      setAdjustOpen(false);
      loadData();
    } catch (e) {
      messageApi.error('调整比例失败');
    } finally {
      setAdjusting(false);
    }
  };

  const handleComplete = async () => {
    if (!grayId) return;
    try {
      await grayApi.complete(grayId);
      messageApi.success('灰度已完成');
      loadData();
    } catch (e) {
      messageApi.error('完成灰度失败');
    }
  };

  const handleRollback = async () => {
    if (!grayId) return;
    try {
      await grayApi.rollback(grayId);
      messageApi.success('灰度已回滚');
      loadData();
    } catch (e) {
      messageApi.error('回滚灰度失败');
    }
  };

  const isRunning = data?.status === 'RUNNING';

  return (
    <div>
      {contextHolder}
      <div style={{ marginBottom: 16 }}>
        <Button icon={<ArrowLeftOutlined />} onClick={() => navigate('/gray')}>返回</Button>
      </div>

      <Card title="灰度发布详情" loading={loading} style={{ marginBottom: 16 }}>
        {data && (
          <Descriptions column={2} bordered>
            <Descriptions.Item label="策略ID">{data.strategyId}</Descriptions.Item>
            <Descriptions.Item label="灰度ID">{data.grayId}</Descriptions.Item>
            <Descriptions.Item label="原版本">{data.fromVersion}</Descriptions.Item>
            <Descriptions.Item label="新版本">{data.toVersion}</Descriptions.Item>
            <Descriptions.Item label="灰度类型">
              {data.grayType === 'PERCENTAGE' ? '按比例' : '按特征'}
            </Descriptions.Item>
            <Descriptions.Item label="灰度比例">
              <Progress percent={data.grayPercent} style={{ maxWidth: 200 }} />
            </Descriptions.Item>
            <Descriptions.Item label="状态">
              <Tag color={statusColorMap[data.status]}>{statusTextMap[data.status]}</Tag>
            </Descriptions.Item>
            <Descriptions.Item label="开始时间">
              {data.startedAt ? dayjs(data.startedAt).format('YYYY-MM-DD HH:mm:ss') : '-'}
            </Descriptions.Item>
            <Descriptions.Item label="持续时间" span={2}>
              {data.startedAt
                ? dayjs(data.completedAt || undefined ? dayjs(data.completedAt) : dayjs()).diff(dayjs(data.startedAt), 'minute') + ' 分钟'
                : '-'}
            </Descriptions.Item>
            {data.grayRules && (
              <Descriptions.Item label="灰度规则" span={2}>{data.grayRules}</Descriptions.Item>
            )}
          </Descriptions>
        )}
      </Card>

      {isRunning && (
        <Card title="操作">
          <Space>
            <Button type="primary" onClick={() => setAdjustOpen(true)}>调整比例</Button>
            <Popconfirm title="确认完成该灰度?" onConfirm={handleComplete}>
              <Button>完成灰度</Button>
            </Popconfirm>
            <Popconfirm title="确认回滚该灰度?" onConfirm={handleRollback}>
              <Button danger>灰度回滚</Button>
            </Popconfirm>
          </Space>
        </Card>
      )}

      <Modal
        title="调整灰度比例"
        open={adjustOpen}
        onOk={handleAdjust}
        onCancel={() => setAdjustOpen(false)}
        confirmLoading={adjusting}
        okText="确认"
        cancelText="取消"
      >
        <div style={{ marginBottom: 8 }}>新的灰度比例：</div>
        <InputNumber
          min={0}
          max={100}
          value={newPercent}
          onChange={(v) => setNewPercent(v ?? 0)}
          style={{ width: '100%' }}
        />
      </Modal>
    </div>
  );
}
