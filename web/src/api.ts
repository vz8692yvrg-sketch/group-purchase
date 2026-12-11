import axios, { type AxiosError, type AxiosResponse } from 'axios'
import { message } from 'antd'
import type { LoginResult, Result, Role } from './types'

export const TOKEN_KEY = 'gp_token'
export const USER_KEY = 'gp_user'

/** 登录态变化事件：登录、退出、令牌失效时广播，让路由外壳重新读取 localStorage */
export const AUTH_EVENT = 'gp-auth-change'

export function notifyAuthChange(): void {
  window.dispatchEvent(new Event(AUTH_EVENT))
}

/** 底层实例：只做令牌注入与错误提示，不改写响应体，便于类型推导 */
export const http = axios.create({ baseURL: '/api', timeout: 15000 })

http.interceptors.request.use((cfg) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) cfg.headers.Authorization = `Bearer ${token}`
  return cfg
})

function handleUnauthorized(): void {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
  notifyAuthChange()
  if (location.pathname !== '/login') location.href = '/login'
}

http.interceptors.response.use(
  (res: AxiosResponse) => {
    const body = res.data as Result<unknown> | undefined
    // blob 等二进制响应没有 code 字段，直接放行
    if (body && typeof body.code === 'number' && body.code !== 0) {
      if (body.code === 40101) handleUnauthorized()
      message.error(body.message || '请求失败')
      return Promise.reject(new Error(body.message || '请求失败'))
    }
    return res
  },
  (err: AxiosError<Result<unknown>>) => {
    const body = err.response?.data
    if (body && typeof body.code === 'number' && body.code === 40101) handleUnauthorized()
    message.error(body?.message || '网络异常，请检查后端是否已启动')
    return Promise.reject(err)
  }
)

/** GET 并解包 data 字段 */
export async function get<T>(url: string, params?: Record<string, unknown>): Promise<T> {
  const res = await http.get<Result<T>>(url, { params })
  return res.data.data
}

/** POST 并解包 data 字段 */
export async function post<T>(url: string, body?: unknown): Promise<T> {
  const res = await http.post<Result<T>>(url, body)
  return res.data.data
}

/** PUT 并解包 data 字段 */
export async function put<T>(url: string, body?: unknown): Promise<T> {
  const res = await http.put<Result<T>>(url, body)
  return res.data.data
}

/** PATCH 并解包 data 字段（query 用于 ?status=0 这类参数） */
export async function patch<T>(url: string, params?: Record<string, unknown>, body?: unknown): Promise<T> {
  const res = await http.patch<Result<T>>(url, body, { params })
  return res.data.data
}

/** DELETE 并解包 data 字段 */
export async function del<T>(url: string): Promise<T> {
  const res = await http.delete<Result<T>>(url)
  return res.data.data
}

/** 上传图片：返回后端写入后的相对地址（/uploads/xxx.png） */
export async function upload(file: File): Promise<string> {
  const form = new FormData()
  form.append('file', file)
  const res = await http.post<Result<string>>('/files/upload', form)
  return res.data.data
}

export function currentUser(): LoginResult | null {
  const raw = localStorage.getItem(USER_KEY)
  if (!raw) return null
  try {
    return JSON.parse(raw) as LoginResult
  } catch {
    return null
  }
}

export function hasRole(role: Role): boolean {
  const u = currentUser()
  return !!u && Array.isArray(u.roles) && u.roles.includes(role)
}

export default http
