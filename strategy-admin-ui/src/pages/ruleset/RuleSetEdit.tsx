import React, { useState, useEffect, useCallback } from 'react';
import { Card, Form, Input, Select, Button, Space, Table, Tag, Popconfirm, Modal, message, Divider } from 'antd';
import { ArrowLeftOutlined, PlusOutlined, DeleteOutlined } from '@ant-design/icons';
import { useNavigate, useParams } from 'react-router-dom';
import dayjs from 'dayjs';
import { ruleSetApi, ruleApi } from '../../api/ruleSet';
import type { RuleSet, Rule, RuleStatus, ActionType } from '../../types';

const { TextArea } = Input;

const sceneOptions = [
  { value: 'TRADE', label: '交易' },
  { value: 'MARKETING', label: '营销' },
  { value: 'ACCOUNT', label: '账户' },
  { value: 'CONTENT', label: '内容' },
];

const ruleStatusColorMap: Record<RuleStatus, string> = {
  DRAFT: 'default',
  REVIEW: 'blue',
  ACTIVE: 'green',
  DISABLED: 'red',
  ARCHIVED: 'gray',
};

const actionTypeTextMap: Record<ActionType, string> = {
  PASS: '放行',
  BLOCK: '拦截',
  REVIEW: '人审',
  LIMIT: '限流',
};

export default function RuleSetEdit() {
  const navigate = useNavigate();
  const { ruleSetId } = useParams();
  const isEdit = !!ruleSetId;
  const [form] = Form.useForm();
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [rules, setRules] = useState<Rule[]>([]);
  const [allRules, setAllRules] = useState<Rule[]>([]);
  const [addModalOpen, setAddModalOpen] = useState(false);
  const [selectedRuleIds, setSelectedRuleIds] = useState<string[]>([]);
  const [messageApi, contextHolder] = message.useMessage();

  const loadData = useCallback(async () => {
    if (!ruleSetId) return;
    setLoading(true);
    try {
      const rs = await ruleSetApi.get(ruleSetId);
      form.setFieldsValue({
        ruleSetId: rs.ruleSetId,
        ruleSetName: rs.ruleSetName,
        scene: rs.scene,
        description: rs.description,
        routingFeature: rs.routingFeature,
        routingValue: rs.routingValue,
      });
      try {
        const rsRules = await ruleSetApi.getRules(ruleSetId);
        setRules(rsRules);
      } catch {
        setRules([]);
      }
    } catch {
      messageApi.error('加载规则集失败');
    } finally {
      setLoading(false);
    }
  }, [ruleSetId, form, messageApi]);

  useEffect(() => {
    if (isEdit) loadData();
  }, [isEdit, loadData]);

  const loadAllRules = useCallback(async () => {
    try {
      const res = await ruleApi.list();
      setAllRules(res);
    } catch {
      messageApi.error('加载规则列表失败');
    }
  }, [messageApi]);

  const handleOpenAddModal = async () => {
    await loadAllRules();
    setSelectedRuleIds([]);
    setAddModalOpen(true);
  };

  const handleAssignRules = async () => {
    if (selectedRuleIds.length === 0) {
      messageApi.warning('请选择要添加的规则');
      return;
    }
    try {
      for (const ruleId of selectedRuleIds) {
        await ruleSetApi.assignRule(ruleSetId!, ruleId);
      }
      messageApi.success(`已添加 ${selectedRuleIds.length} 条规则`);
      setAddModalOpen(false);
      loadData();
    } catch {
      messageApi.error('添加规则失败');
    }
  };

  const handleRemoveRule = async (ruleId: string) => {
    try {
      await ruleSetApi.removeRule(ruleSetId!, ruleId);
      messageApi.success('已移除');
      loadData();
    } catch {
      messageApi.error('移除失败');
    }
  };

  const handleSave = async () => {
    try {
      const values = await form.validateFields();
      setSaving(true);
      const payload: Partial<RuleSet> = {
        ruleSetId: values.ruleSetId,
        ruleSetName: values.ruleSetName,
        scene: values.scene,
        description: values.description,
        routingFeature: values.routingFeature || undefined,
        routingValue: values.routingValue || undefined,
        status: 'DRAFT',
      };
      if (isEdit) {
        await ruleSetApi.update(ruleSetId!, payload);
        messageApi.success('保存成功');
      } else {
        await ruleSetApi.create(payload);
        messageApi.success('创建成功');
        navigate('/rule-sets');
      }
    } catch (e) {
      if (!(e instanceof Error && e.message)) {
        messageApi.error('保存失败');
      }
    } finally {
      setSaving(false);
    }
  };

  const availableRules = allRules.filter(
    (r) => !rules.some((rs) => rs.ruleId === r.ruleId)
  );

  const ruleColumns = [
    { title: '规则ID', dataIndex: 'ruleId', key: 'ruleId' },
    { title: '名称', dataIndex: 'ruleName', key: 'ruleName' },
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      render: (s: RuleStatus) => <Tag color={ruleStatusColorMap[s]}>{s}</Tag>,
    },
    {
      title: '动作',
      dataIndex: 'actionType',
      key: 'actionType',
      render: (a: ActionType) => actionTypeTextMap[a] || a,
    },
    { title: '优先级', dataIndex: 'priority', key: 'priority' },
    {
      title: '更新时间',
      dataIndex: 'updatedAt',
      key: 'updatedAt',
      render: (v?: string) => (v ? dayjs(v).format('YYYY-MM-DD HH:mm') : '-'),
    },
    {
      title: '操作',
      key: 'action',
      render: (_: unknown, record: Rule) => (
        <Popconfirm title="确认移除该规则?" onConfirm={() => handleRemoveRule(record.ruleId)}>
          <Button type="link" size="small" danger icon={<DeleteOutlined />}>移除</Button>
        </Popconfirm>
      ),
    },
  ];

  const addRuleColumns = [
    { title: '规则ID', dataIndex: 'ruleId', key: 'ruleId' },
    { title: '名称', dataIndex: 'ruleName', key: 'ruleName' },
    { title: '场景', dataIndex: 'scene', key: 'scene' },
    {
      title: '动作',
      dataIndex: 'actionType',
      key: 'actionType',
      render: (a: ActionType) => actionTypeTextMap[a] || a,
    },
    { title: '优先级', dataIndex: 'priority', key: 'priority' },
  ];

  return (
    <div>
      {contextHolder}
      <Button icon={<ArrowLeftOutlined />} onClick={() => navigate('/rule-sets')} style={{ marginBottom: 16 }}>
        返回列表
      </Button>

      <Card title={isEdit ? '编辑规则集' : '新建规则集'} loading={loading}>
        <Form form={form} layout="vertical">
          <Form.Item name="ruleSetId" label="规则集ID" rules={[{ required: true, message: '请输入规则集ID' }]}>
            <Input placeholder="如: rs_high_risk_v2" disabled={isEdit} />
          </Form.Item>
          <Form.Item name="ruleSetName" label="规则集名称" rules={[{ required: true, message: '请输入规则集名称' }]}>
            <Input placeholder="规则集名称" />
          </Form.Item>
          <Form.Item name="scene" label="场景" rules={[{ required: true, message: '请选择场景' }]}>
            <Select options={sceneOptions} placeholder="选择场景" disabled={isEdit} />
          </Form.Item>
          <Form.Item name="description" label="描述">
            <TextArea rows={2} placeholder="规则集描述" />
          </Form.Item>
          <Form.Item name="routingFeature" label="路由特征（可选，用于DAG剪枝）">
            <Input placeholder="如: user.risk_level" />
          </Form.Item>
          <Form.Item name="routingValue" label="路由阈值（可选）">
            <Input placeholder="如: 3" />
          </Form.Item>
        </Form>
      </Card>

      {isEdit && (
        <Card
          title="关联规则"
          style={{ marginTop: 16 }}
          extra={<Button type="primary" icon={<PlusOutlined />} onClick={handleOpenAddModal}>添加规则</Button>}
        >
          <Table
            rowKey="ruleId"
            columns={ruleColumns}
            dataSource={rules}
            pagination={{ pageSize: 10 }}
            size="small"
          />
        </Card>
      )}

      <Divider />
      <Space>
        <Button type="primary" loading={saving} onClick={handleSave}>保存</Button>
      </Space>

      <Modal
        title="添加规则到规则集"
        open={addModalOpen}
        onOk={handleAssignRules}
        onCancel={() => setAddModalOpen(false)}
        width={800}
        destroyOnClose
      >
        <Table
          rowKey="ruleId"
          columns={addRuleColumns}
          dataSource={availableRules}
          rowSelection={{
            type: 'checkbox',
            selectedRowKeys: selectedRuleIds,
            onChange: (keys) => setSelectedRuleIds(keys as string[]),
          }}
          pagination={{ pageSize: 5 }}
          size="small"
        />
      </Modal>
    </div>
  );
}
