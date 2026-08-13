import { get, post, put } from './client';
import type { GrayRelease } from '../types';

export const grayApi = {
  start: (body: {
    strategyId: string; fromVersion: number; toVersion: number;
    grayType: string; grayPercent: number; grayRules?: string;
  }) => post<GrayRelease>('/api/gray/start', body),
  adjust: (grayId: string, grayPercent: number) => put<GrayRelease>(`/api/gray/${grayId}/adjust`, { grayPercent }),
  get: (grayId: string) => get<GrayRelease>(`/api/gray/${grayId}`),
  list: (strategyId: string) => get<GrayRelease[]>(`/api/gray?strategyId=${strategyId}`),
  complete: (grayId: string) => post<void>(`/api/gray/${grayId}/complete`),
  rollback: (grayId: string) => post<void>(`/api/gray/${grayId}/rollback`),
};
