import { get, post, put, del } from './client';
import type { Strategy, StrategyDTO, StrategyVersion, StrategyDiff, AuditLog } from '../types';

export const strategyApi = {
  list: (scene?: string) => get<Strategy[]>('/api/strategies' + (scene ? `?scene=${scene}` : '')),
  get: (id: string) => get<StrategyDTO>(`/api/strategies/${id}`),
  create: (dto: StrategyDTO) => post<StrategyDTO>('/api/strategies', dto),
  update: (id: string, dto: StrategyDTO) => put<StrategyDTO>(`/api/strategies/${id}`, dto),
  archive: (id: string) => del<void>(`/api/strategies/${id}`),
  publish: (id: string) => post<StrategyVersion>(`/api/strategies/${id}/publish`),
  rollback: (id: string, version: number) => post<void>(`/api/strategies/${id}/rollback/${version}`),
  validate: (id: string) => post<unknown>(`/api/strategies/${id}/validate`),
  preview: (id: string, features: unknown) => post<unknown>(`/api/strategies/${id}/preview`, features),
};

export const versionApi = {
  list: (strategyId: string) => get<StrategyVersion[]>(`/api/versions/${strategyId}`),
  get: (strategyId: string, version: number) => get<StrategyVersion>(`/api/versions/${strategyId}/${version}`),
  diff: (strategyId: string, v1: number, v2: number) => get<StrategyDiff>(`/api/versions/${strategyId}/diff/${v1}/${v2}`),
  audit: (strategyId: string) => get<AuditLog[]>(`/api/audit/${strategyId}`),
};
