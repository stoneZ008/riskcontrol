import React, { useState, useEffect, useCallback } from 'react';
import { Card, Form, Input, Select, Button, Space, Popconfirm, message, Divider } from 'antd';
import { ArrowLeftOutlined } from '@ant-design/icons';
import { useNavigate, useParams } from 'react-router-dom';
import { strategyApi } from '../../api/strategy';
import type { StrategyDTO, StrategyNode, StrategyEdge } from '../../types';
import DAGEditor from '../../components/DAGEditor';

const { TextArea } = Input;

const sceneOptions = [
  { value: 'TRADE', label: '交易' },
  { value: 'MARKETING', label: '营销' },
  { value: 'ACCOUNT', label: '账户' },
  { value: 'CONTENT', label: '内容' },
];

export default function StrategyEdit() {
  const navigate = useNavigate();
  const { strategyId } = useParams();
  const isEdit = !!strategyId;
  const [form] = Form.useForm();
  const [nodes, setNodes] = useState<StrategyNode[]>([]);
  const [edges, setEdges] = useState<StrategyEdge[]>([]);
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [dagKey, setDagKey] = useState(0);
  const [messageApi, contextHolder] = message.useMessage();

  const loadData = useCallback(async () => {
    if (!strategyId) return;
    setLoading(true);
    try {
      const dto = await strategyApi.get(strategyId);
      form.setFieldsValue({
        strategyId: dto.strategy.strategyId,
        name: dto.strategy.name,
        scene: dto.strategy.scene,
        description: dto.strategy.description,
      });
      setNodes(dto.nodes || []);
      setEdges(dto.edges || []);
      setDagKey((k) => k + 1);
    } catch {
      messageApi.error('加载策略失败');
    } finally {
      setLoading(false);
    }
  }, [strategyId, form, messageApi]);

  useEffect(() => {
    if (isEdit) loadData();
  }, [isEdit, loadData]);

  const handleDagChange = useCallback((newNodes: StrategyNode[], newEdges: StrategyEdge[]) => {
    setNodes(newNodes);
    setEdges(newEdges);
  }, []);

  const buildDTO = async (): Promise<StrategyDTO> => {
    const values = await form.validateFields();
    return {
      strategy: {
        strategyId: values.strategyId,
        name: values.name,
        scene: values.scene,
        description: values.description,
        status: 'DRAFT',
        currentVersion: 0,
      },
      nodes,
      edges,
    };
  };

  const handleSave = async () => {
    try {
      const dto = await buildDTO();
      setSaving(true);
      if (isEdit) {
        await strategyApi.update(strategyId!, dto);
        messageApi.success('保存成功');
      } else {
        await strategyApi.create(dto);
        messageApi.success('创建成功');
        navigate('/strategies');
      }
    } catch (e) {
      if (!(e instanceof Error && e.message)) {
        messageApi.error('保存失败');
      }
    } finally {
      setSaving(false);
    }
  };

  const handlePublish = async () => {
    if (!isEdit) { messageApi.warning('请先保存策略'); return; }
    try {
      await strategyApi.publish(strategyId!);
      messageApi.success('发布成功');
      loadData();
    } catch { messageApi.error('发布失败'); }
  };

  const handleValidate = async () => {
    if (!isEdit) { messageApi.warning('请先保存策略'); return; }
    try {
      await strategyApi.validate(strategyId!);
      messageApi.success('校验通过');
    } catch { messageApi.error('校验失败'); }
  };

  return (
    <div>
      {contextHolder}
      <Button icon={<ArrowLeftOutlined />} onClick={() => navigate('/strategies')} style={{ marginBottom: 16 }}>
        返回列表
      </Button>

      <Card title={isEdit ? '编辑策略' : '新建策略'} loading={loading}>
        <Form form={form} layout="vertical">
          <Form.Item name="strategyId" label="策略ID" rules={[{ required: true, message: '请输入策略ID' }]}>
            <Input placeholder="如: strategy_trade_001" disabled={isEdit} />
          </Form.Item>
          <Form.Item name="name" label="策略名称" rules={[{ required: true, message: '请输入策略名称' }]}>
            <Input placeholder="策略名称" />
          </Form.Item>
          <Form.Item name="scene" label="场景" rules={[{ required: true, message: '请选择场景' }]}>
            <Select options={sceneOptions} placeholder="选择场景" />
          </Form.Item>
          <Form.Item name="description" label="描述">
            <TextArea rows={2} placeholder="策略描述" />
          </Form.Item>
        </Form>
      </Card>

      <Card title="DAG 策略编排（拖拽节点到画布，拖拽端口连线）" style={{ marginTop: 16 }}>
        <DAGEditor
          key={dagKey}
          nodes={nodes}
          edges={edges}
          onChange={handleDagChange}
          height={600}
        />
      </Card>

      <Divider />
      <Space>
        <Button type="primary" loading={saving} onClick={handleSave}>保存</Button>
        {isEdit && (
          <>
            <Button onClick={handleValidate}>校验DAG</Button>
            <Popconfirm title="确认发布该策略?" onConfirm={handlePublish}>
              <Button type="primary">发布</Button>
            </Popconfirm>
          </>
        )}
      </Space>
    </div>
  );
}
