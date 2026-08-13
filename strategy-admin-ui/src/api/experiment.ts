import { get, post } from './client';
import type { Experiment, ExperimentReport } from '../types';

export const experimentApi = {
  create: (exp: Experiment) => post<Experiment>('/api/experiments', exp),
  list: (strategyId?: string) => get<Experiment[]>('/api/experiments' + (strategyId ? `?strategyId=${strategyId}` : '')),
  get: (id: string) => get<Experiment>(`/api/experiments/${id}`),
  start: (id: string) => post<void>(`/api/experiments/${id}/start`),
  pause: (id: string) => post<void>(`/api/experiments/${id}/pause`),
  complete: (id: string) => post<void>(`/api/experiments/${id}/complete`),
  report: (id: string) => get<ExperimentReport>(`/api/experiments/${id}/report`),
};
