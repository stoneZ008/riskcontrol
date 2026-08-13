import React, { useRef, useEffect, useCallback, useState } from 'react';
import { Graph } from '@antv/x6';
import { Button, Space, Modal, Form, Input, Select, message, Popconfirm } from 'antd';
import {
  DeleteOutlined,
  ApartmentOutlined,
  EditOutlined,
  FullscreenOutlined,
} from '@ant-design/icons';
import type { StrategyNode, StrategyEdge, NodeType, RuleSet } from '../../types';
import { nodeTypeConfigs, nodeTypeOptions } from './nodeConfigs';
import { ruleSetApi } from '../../api/ruleSet';

const { TextArea } = Input;

export interface DAGEditorProps {
  nodes: StrategyNode[];
  edges: StrategyEdge[];
  onChange: (nodes: StrategyNode[], edges: StrategyEdge[]) => void;
  height?: number;
  readOnly?: boolean;
}

function buildNodeAttrs(nodeType: NodeType, label: string) {
  const c = nodeTypeConfigs[nodeType];
  return {
    body: { fill: c.bgColor, stroke: c.borderColor },
    badge: { fill: c.color },
    badgeText: { text: c.icon },
    labelText: { text: label || '未命名' },
  };
}

function mergeAttrs(base: Record<string, Record<string, unknown>>, override: Record<string, Record<string, unknown>>) {
  const result: Record<string, Record<string, unknown>> = {};
  for (const key of new Set([...Object.keys(base), ...Object.keys(override)])) {
    result[key] = { ...base[key], ...override[key] };
  }
  return result;
}

const NODE_MARKUP = [
  { tagName: 'rect', selector: 'body' },
  { tagName: 'rect', selector: 'badge' },
  { tagName: 'text', selector: 'badgeText' },
  { tagName: 'text', selector: 'labelText' },
];

const NODE_ATTRS = {
  body: { width: 220, height: 56, rx: 10, ry: 10, strokeWidth: 2 },
  badge: { refX: 10, refY: 12, width: 32, height: 32, rx: 6, ry: 6 },
  badgeText: { refX: 26, refY: 34, textAnchor: 'middle', fontSize: 13, fontWeight: 700, fill: '#fff' },
  labelText: { refX: 52, refY: 34, textAnchor: 'start', fontSize: 16, fontWeight: 600, fill: '#333' },
};

const PORT_GROUPS = {
  in: { position: 'left', attrs: { circle: { r: 6, magnet: true, stroke: '#5b95ff', strokeWidth: 2, fill: '#fff' } } },
  out: { position: 'right', attrs: { circle: { r: 6, magnet: true, stroke: '#5b95ff', strokeWidth: 2, fill: '#fff' } } },
};

export default function DAGEditor({
  nodes, edges, onChange, height = 600, readOnly = false,
}: DAGEditorProps) {
  const containerRef = useRef<HTMLDivElement>(null);
  const graphRef = useRef<Graph | null>(null);
  const selectedRef = useRef<{ type: 'node' | 'edge'; id: string } | null>(null);
  const [hasSelection, setHasSelection] = useState(false);
  const [editModalOpen, setEditModalOpen] = useState(false);
  const [form] = Form.useForm();
  const [messageApi, contextHolder] = message.useMessage();
  const [ruleSets, setRuleSets] = useState<RuleSet[]>([]);
  const nodeTypeWatch = Form.useWatch('nodeType', form);

  const syncToParent = useCallback(() => {
    const graph = graphRef.current;
    if (!graph) return;
    const allNodes: StrategyNode[] = graph.getNodes().map((n) => {
      const d = n.getData();
      const p = n.getPosition();
      return {
        nodeId: n.id as string,
        nodeType: d.nodeType as NodeType,
        label: d.label || '',
        config: d.config || '{}',
        positionX: p.x, positionY: p.y,
      };
    });
    const allEdges: StrategyEdge[] = graph.getEdges().map((e, i) => {
      const d = e.getData();
      return {
        edgeId: d?.edgeId || `edge_${i}`,
        sourceNodeId: e.getSourceCellId() || '',
        targetNodeId: e.getTargetCellId() || '',
        condition: d?.condition || '', label: d?.label || '',
      };
    });
    onChange(allNodes, allEdges);
  }, [onChange]);

  const addNodeToGraph = useCallback((nd: StrategyNode) => {
    const graph = graphRef.current;
    if (!graph) return;
    graph.addNode({
      id: nd.nodeId,
      shape: 'rect',
      x: nd.positionX, y: nd.positionY,
      width: 220, height: 56,
      markup: NODE_MARKUP,
      attrs: mergeAttrs(NODE_ATTRS, buildNodeAttrs(nd.nodeType, nd.label)),
      data: { nodeType: nd.nodeType, label: nd.label, config: nd.config },
      ports: {
        groups: PORT_GROUPS,
        items: [
          { id: 'in', group: 'in' },
          { id: 'out', group: 'out' },
        ],
      },
    });
  }, []);

  const addEdgeToGraph = useCallback((ed: StrategyEdge) => {
    const graph = graphRef.current;
    if (!graph) return;
    const cfg: Record<string, unknown> = {
      source: { cell: ed.sourceNodeId, port: 'out' },
      target: { cell: ed.targetNodeId, port: 'in' },
      data: { edgeId: ed.edgeId, condition: ed.condition, label: ed.label },
      attrs: { line: { stroke: '#b1b1b1', strokeWidth: 1.5, targetMarker: { name: 'block', width: 8, height: 8 } } },
      router: { name: 'manhattan' },
      connector: { name: 'rounded' },
    };
    if (ed.condition) {
      cfg.labels = [{ position: 0.5, attrs: { label: { text: ed.condition, fontSize: 11, fill: '#666' } } }];
    }
    graph.addEdge(cfg);
  }, []);

  useEffect(() => {
    if (!containerRef.current) return;
    const graph: Graph = new Graph({
      container: containerRef.current,
      grid: { visible: true, type: 'dot', size: 10 },
      panning: !readOnly,
      mousewheel: { enabled: true, minScale: 0.3, maxScale: 2 },
      connecting: {
        router: { name: 'manhattan' },
        connector: { name: 'rounded' },
        anchor: 'center',
        allowBlank: false, allowLoop: false, allowMulti: false,
        highlight: true,
        validateConnection({ sourceCell, targetCell, sourcePort, targetPort }) {
          if (!sourceCell || !targetCell) return false;
          if (sourceCell === targetCell) return false;
          if (sourcePort !== 'out' || targetPort !== 'in') return false;
          return true;
        },
        createEdge() {
          return graph.createEdge({
            shape: 'edge',
            attrs: { line: { stroke: '#b1b1b1', strokeWidth: 1.5, targetMarker: { name: 'block', width: 8, height: 8 } } },
            router: { name: 'manhattan' },
            connector: { name: 'rounded' },
          });
        },
      },
      highlighting: {
        magnetAvailable: { name: 'stroke', args: { padding: 4, attrs: { strokeWidth: 3, stroke: '#5b95ff' } } },
        magnetAdsorbed: { name: 'stroke', args: { padding: 4, attrs: { strokeWidth: 3, stroke: '#52c41a' } } },
      },
      interacting: readOnly ? false : { nodeMovable: true, edgeMovable: false },
    });
    graphRef.current = graph;

    nodes.forEach((n) => addNodeToGraph(n));
    edges.forEach((e) => addEdgeToGraph(e));

    graph.on('node:click', ({ node }: any) => {
      selectedRef.current = { type: 'node', id: node.id };
      setHasSelection(true);
    });
    graph.on('edge:click', ({ edge }: any) => {
      selectedRef.current = { type: 'edge', id: edge.id };
      setHasSelection(true);
    });
    graph.on('blank:click', () => { selectedRef.current = null; setHasSelection(false); });

    graph.on('node:dblclick', ({ node }: any) => {
      if (readOnly) return;
      const d = node.getData();
      form.setFieldsValue({ nodeId: node.id, nodeType: d.nodeType, label: d.label, config: d.config });
      setEditModalOpen(true);
    });

    graph.on('node:change:position', () => syncToParent());

    graph.on('edge:connected', ({ edge }: any) => {
      if (!edge.getSourceNode() || !edge.getTargetNode()) return;
      edge.setData({ edgeId: `edge_${Date.now()}`, condition: '', label: '' });
      edge.appendLabel({ attrs: { label: { text: '', fontSize: 11, fill: '#666' } } });
      syncToParent();
    });

    graph.on('node:removed', () => syncToParent());
    graph.on('edge:removed', () => syncToParent());

    return () => { graph.dispose(); graphRef.current = null; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const handleDrop = useCallback((e: React.DragEvent) => {
    e.preventDefault();
    if (readOnly) return;
    const graph = graphRef.current;
    if (!graph) return;
    const nodeType = e.dataTransfer.getData('nodeType') as NodeType;
    if (!nodeType) return;
    const point = graph.clientToLocal(e.clientX, e.clientY);
    const c = nodeTypeConfigs[nodeType];
    addNodeToGraph({
      nodeId: `${nodeType.toLowerCase()}_${Date.now().toString(36)}`,
      nodeType, label: c.label, config: '{}',
      positionX: point.x, positionY: point.y,
    });
    syncToParent();
  }, [addNodeToGraph, syncToParent, readOnly]);

  const handleDelete = useCallback(() => {
    const graph = graphRef.current;
    if (!graph || !selectedRef.current) return;
    const cell = graph.getCellById(selectedRef.current.id);
    if (cell) graph.removeCell(cell);
    selectedRef.current = null;
    setHasSelection(false);
    messageApi.success('已删除');
  }, [messageApi]);

  const handleAutoLayout = useCallback(() => {
    const graph = graphRef.current;
    if (!graph) return;
    const all = graph.getNodes();
    const cols = Math.ceil(Math.sqrt(all.length));
    all.forEach((node, i) => {
      node.setPosition((i % cols) * 280 + 50, Math.floor(i / cols) * 140 + 50);
    });
    syncToParent();
  }, [syncToParent]);

  const openEditForSelected = () => {
    if (selectedRef.current?.type !== 'node') return;
    const cell = graphRef.current?.getCellById(selectedRef.current.id);
    if (cell) {
      const d = cell.getData();
      form.setFieldsValue({ nodeId: cell.id, nodeType: d.nodeType, label: d.label, config: d.config });
      setEditModalOpen(true);
    }
  };

  useEffect(() => {
    if (editModalOpen) {
      ruleSetApi.list().then(setRuleSets).catch(() => {});
    }
  }, [editModalOpen]);

  const handleRuleSetSelect = (ruleSetId: string) => {
    const selected = ruleSets.find((rs) => rs.ruleSetId === ruleSetId);
    if (selected) {
      form.setFieldsValue({
        config: JSON.stringify({ ruleSetId: selected.ruleSetId }),
        label: selected.ruleSetName,
      });
    }
  };

  const handleEditSave = async () => {
    try {
      const v = await form.validateFields();
      const graph = graphRef.current;
      if (!graph) return;
      const cell = graph.getCellById(v.nodeId);
      if (cell) {
        cell.setData({ nodeType: v.nodeType, label: v.label, config: v.config });
        cell.setAttrs(mergeAttrs(NODE_ATTRS, buildNodeAttrs(v.nodeType, v.label)));
      }
      setEditModalOpen(false);
      syncToParent();
      messageApi.success('节点已更新');
    } catch { /* validation */ }
  };

  return (
    <div>
      {contextHolder}
      <div style={{ display: 'flex', height }}>
        {!readOnly && (
          <div className="dag-node-panel">
            <div style={{ fontSize: 12, fontWeight: 600, color: '#666', marginBottom: 8 }}>
              节点面板（拖拽到画布）
            </div>
            {(Object.keys(nodeTypeConfigs) as NodeType[]).map((type) => {
              const c = nodeTypeConfigs[type];
              return (
                <div key={type} className="dag-node-item" draggable
                  onDragStart={(e) => { e.dataTransfer.setData('nodeType', type); e.dataTransfer.effectAllowed = 'copy'; }}
                  style={{ borderColor: c.borderColor, color: c.color }}
                >
                  <span style={{
                    display: 'inline-block', width: 20, height: 20, lineHeight: '20px',
                    textAlign: 'center', borderRadius: 4, background: c.color,
                    color: '#fff', fontSize: 10, fontWeight: 700, marginRight: 6,
                  }}>{c.icon}</span>
                  {c.label}
                </div>
              );
            })}
          </div>
        )}
        <div style={{ flex: 1, position: 'relative' }}>
          {!readOnly && (
            <div style={{ position: 'absolute', top: 8, right: 8, zIndex: 10 }}>
              <Space>
                <Button size="small" icon={<EditOutlined />}
                  disabled={!hasSelection || selectedRef.current?.type !== 'node'}
                  onClick={openEditForSelected}>编辑</Button>
                <Popconfirm title="确认删除选中元素？" onConfirm={handleDelete}>
                  <Button size="small" danger icon={<DeleteOutlined />} disabled={!hasSelection}>删除</Button>
                </Popconfirm>
                <Button size="small" icon={<ApartmentOutlined />} onClick={handleAutoLayout}>自动布局</Button>
                <Button size="small" icon={<FullscreenOutlined />}
                  onClick={() => graphRef.current?.zoomToFit({ padding: 20 })}>适应画布</Button>
              </Space>
            </div>
          )}
          <div ref={containerRef} onDrop={handleDrop}
            onDragOver={(e) => { e.preventDefault(); e.dataTransfer.dropEffect = 'copy'; }}
            style={{ width: '100%', height: '100%' }}
          />
        </div>
      </div>
      <Modal title="编辑节点" open={editModalOpen} onOk={handleEditSave}
        onCancel={() => setEditModalOpen(false)} okText="保存" cancelText="取消" destroyOnClose>
        <Form form={form} layout="vertical">
          <Form.Item name="nodeId" label="节点ID"><Input disabled /></Form.Item>
          <Form.Item name="nodeType" label="节点类型" rules={[{ required: true }]}>
            <Select options={nodeTypeOptions} />
          </Form.Item>
          <Form.Item name="label" label="节点名称" rules={[{ required: true, message: '请输入节点名称' }]}>
            <Input placeholder="节点名称" />
          </Form.Item>
          {nodeTypeWatch === 'RULE_SET' && (
            <Form.Item label="选择规则集">
              <Select
                placeholder="选择已有规则集（自动填充配置）"
                onChange={handleRuleSetSelect}
                options={ruleSets.map((rs) => ({
                  value: rs.ruleSetId,
                  label: `${rs.ruleSetName} (${rs.ruleSetId})`,
                }))}
                allowClear
              />
            </Form.Item>
          )}
          <Form.Item name="config" label="配置(JSON)">
            <TextArea rows={4} placeholder='{"key":"value"}' />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
}
