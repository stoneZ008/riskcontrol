export type StrategyStatus = 'DRAFT' | 'PUBLISHED' | 'GRAY' | 'ARCHIVED';
export type NodeType = 'RULE_SET' | 'CONDITION' | 'FEATURE_QUERY' | 'ACTION' | 'MERGE';
export type GrayType = 'PERCENTAGE' | 'FEATURE';
export type GrayStatus = 'PENDING' | 'RUNNING' | 'COMPLETED' | 'ROLLED_BACK';
export type ExperimentStatus = 'DRAFT' | 'RUNNING' | 'PAUSED' | 'COMPLETED';

export interface Strategy {
  id?: number;
  strategyId: string;
  name: string;
  scene: string;
  description?: string;
  status: StrategyStatus;
  currentVersion: number;
  createdBy?: string;
  updatedBy?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface StrategyNode {
  id?: number;
  nodeId: string;
  strategyId?: string;
  nodeType: NodeType;
  label: string;
  config: string;
  positionX: number;
  positionY: number;
}

export interface StrategyEdge {
  id?: number;
  edgeId: string;
  strategyId?: string;
  sourceNodeId: string;
  targetNodeId: string;
  condition?: string;
  label?: string;
}

export interface StrategyDTO {
  strategy: Strategy;
  nodes: StrategyNode[];
  edges: StrategyEdge[];
}

export interface StrategyVersion {
  id?: number;
  strategyId: string;
  version: number;
  snapshot: string;
  changeDescription?: string;
  createdBy?: string;
  createdAt?: string;
}

export interface DiffChange {
  type: string;
  detail: string;
  nodeId?: string;
  oldConfig?: string;
  newConfig?: string;
}

export interface StrategyDiff {
  strategyId: string;
  fromVersion: number;
  toVersion: number;
  changes: DiffChange[];
}

export interface AuditLog {
  id?: number;
  strategyId: string;
  action: string;
  operator: string;
  fromVersion?: number;
  toVersion?: number;
  detail?: string;
  createdAt?: string;
}

export interface GrayRelease {
  id?: number;
  grayId: string;
  strategyId: string;
  fromVersion: number;
  toVersion: number;
  grayType: GrayType;
  grayPercent: number;
  grayRules?: string;
  status: GrayStatus;
  metrics?: string;
  startedAt?: string;
  completedAt?: string;
  createdBy?: string;
  createdAt?: string;
}

export interface ExperimentVariant {
  id?: number;
  experimentId?: string;
  name: string;
  strategyVersion: number;
  trafficSplit: number;
  isControl: boolean;
  metrics?: string;
}

export interface Experiment {
  id?: number;
  experimentId: string;
  name: string;
  strategyId: string;
  status: ExperimentStatus;
  trafficPercentage: number;
  startTime?: string;
  endTime?: string;
  description?: string;
  createdBy?: string;
  createdAt?: string;
  variants?: ExperimentVariant[];
}

export interface VariantMetrics {
  blockRate: number;
  reviewRate: number;
  passRate: number;
  falsePositiveRate: number;
  avgLatencyMs: number;
}

export interface VariantReport {
  name: string;
  strategyVersion: number;
  sampleCount: number;
  metrics: VariantMetrics;
}

export interface SignificanceTestResult {
  metric: string;
  pValue: number;
  isSignificant: boolean;
  confidenceLevel: number;
  improvement: string;
}

export interface ExperimentReport {
  experimentId: string;
  name: string;
  status: string;
  variants: VariantReport[];
  significanceTest?: SignificanceTestResult;
  startedAt?: string;
  duration?: string;
}

export interface ApiResponse<T> {
  code: number;
  message: string;
  data: T;
}

export type RuleSetStatus = 'DRAFT' | 'ACTIVE' | 'DISABLED';
export type RuleStatus = 'DRAFT' | 'REVIEW' | 'ACTIVE' | 'DISABLED' | 'ARCHIVED';
export type ActionType = 'PASS' | 'BLOCK' | 'REVIEW' | 'LIMIT';

export interface RuleSet {
  id?: number;
  ruleSetId: string;
  ruleSetName: string;
  scene: string;
  description?: string;
  routingFeature?: string;
  routingValue?: string;
  status: RuleSetStatus;
  createdBy?: string;
  updatedBy?: string;
  createdAt?: string;
  updatedAt?: string;
  rules?: Rule[];
}

export interface Rule {
  id?: number;
  ruleId: string;
  ruleName: string;
  scene: string;
  description?: string;
  priority: number;
  status: RuleStatus;
  expression: string;
  features?: string[];
  actionType: ActionType;
  actionDetail?: string;
  actionExpireHours?: number;
  grayPercent?: number;
  ruleSetId?: string;
  currentVersion?: number;
  createdBy?: string;
  updatedBy?: string;
  createdAt?: string;
  updatedAt?: string;
}
