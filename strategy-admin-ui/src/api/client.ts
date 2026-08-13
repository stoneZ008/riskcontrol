import axios from 'axios';
import type { ApiResponse } from '../types';

const client = axios.create({
  baseURL: '/strategy-admin',
  headers: { 'Content-Type': 'application/json' },
});

client.interceptors.request.use((config) => {
  const operator = localStorage.getItem('operator') || 'admin';
  config.headers['X-Operator'] = operator;
  return config;
});

client.interceptors.response.use(
  (response) => response.data,
  (error) => {
    console.error('API Error:', error);
    return Promise.reject(error);
  }
);

export async function get<T>(url: string): Promise<T> {
  const res = await client.get<ApiResponse<T>>(url);
  return (res as unknown as ApiResponse<T>).data;
}

export async function post<T>(url: string, body?: unknown): Promise<T> {
  const res = await client.post<ApiResponse<T>>(url, body);
  return (res as unknown as ApiResponse<T>).data;
}

export async function put<T>(url: string, body?: unknown): Promise<T> {
  const res = await client.put<ApiResponse<T>>(url, body);
  return (res as unknown as ApiResponse<T>).data;
}

export async function del<T>(url: string): Promise<T> {
  const res = await client.delete<ApiResponse<T>>(url);
  return (res as unknown as ApiResponse<T>).data;
}

export { client };
