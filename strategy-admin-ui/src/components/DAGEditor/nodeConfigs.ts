import type { NodeType } from '../../types';

export interface NodeTypeConfig {
  color: string;
  bgColor: string;
  borderColor: string;
  icon: string;
  label: string;
  description: string;
}

export const nodeTypeConfigs: Record<NodeType, NodeTypeConfig> = {
  FEATURE_QUERY: {
    color: '#1677ff',
    bgColor: '#e6f4ff',
    borderColor: '#1677ff',
    icon: 'FQ',
    label: '特征查询',
    description: '查询用户/交易特征',
  },
  CONDITION: {
    color: '#fa8c16',
    bgColor: '#fff7e6',
    borderColor: '#fa8c16',
    icon: 'IF',
    label: '条件判断',
    description: '基于条件分支路由',
  },
  RULE_SET: {
    color: '#52c41a',
    bgColor: '#f6ffed',
    borderColor: '#52c41a',
    icon: 'RS',
    label: '规则集',
    description: '执行一组规则并输出评分',
  },
  ACTION: {
    color: '#eb2f96',
    bgColor: '#fff0f6',
    borderColor: '#eb2f96',
    icon: 'AC',
    label: '动作',
    description: '执行拦截/放行/人审等动作',
  },
  MERGE: {
    color: '#722ed1',
    bgColor: '#f9f0ff',
    borderColor: '#722ed1',
    icon: 'MG',
    label: '合并',
    description: '合并多条分支',
  },
};

export const nodeTypeOptions = Object.entries(nodeTypeConfigs).map(([value, config]) => ({
  value: value as NodeType,
  label: `${config.icon} ${config.label} (${value})`,
}));
