import { get, post, put, del } from './client';
import type { RuleSet, Rule } from '../types';

export const ruleSetApi = {
  list: (scene?: string) =>
    get<RuleSet[]>(`/api/rule-sets${scene ? `?scene=${scene}` : ''}`),

  get: (ruleSetId: string) =>
    get<RuleSet>(`/api/rule-sets/${ruleSetId}`),

  create: (ruleSet: Partial<RuleSet>) =>
    post<RuleSet>(`/api/rule-sets`, ruleSet),

  update: (ruleSetId: string, ruleSet: Partial<RuleSet>) =>
    put<RuleSet>(`/api/rule-sets/${ruleSetId}`, ruleSet),

  delete: (ruleSetId: string) =>
    del<void>(`/api/rule-sets/${ruleSetId}`),

  activate: (ruleSetId: string) =>
    post<void>(`/api/rule-sets/${ruleSetId}/activate`),

  getRules: (ruleSetId: string) =>
    get<Rule[]>(`/api/rule-sets/${ruleSetId}/rules`),

  assignRule: (ruleSetId: string, ruleId: string) =>
    post<void>(`/api/rule-sets/${ruleSetId}/rules/${ruleId}`),

  removeRule: (ruleSetId: string, ruleId: string) =>
    del<void>(`/api/rule-sets/${ruleSetId}/rules/${ruleId}`),
};

export const ruleApi = {
  list: () =>
    get<Rule[]>(`/api/rules`),

  reload: () =>
    post<void>(`/api/rules/reload`),
};
