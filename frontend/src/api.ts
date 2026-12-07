import axios, { AxiosError } from 'axios'
import { ElMessage } from 'element-plus'

export interface ApiBody<T> {
  code: number
  error: string | null
  message: string
  data: T
}

export const http = axios.create({ timeout: 30000 })

http.interceptors.request.use((config) => {
  const token = sessionStorage.getItem('bed_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ApiBody<unknown>>) => {
    const status = error.response?.status
    const body = error.response?.data
    const message = body?.message || '请求失败'
    if (status === 401) {
      sessionStorage.removeItem('bed_token')
      if (!location.pathname.startsWith('/login')) {
        location.assign('/login')
      }
    } else if (body?.error === 'MUST_CHANGE_PASSWORD' && !location.pathname.startsWith('/password')) {
      location.assign('/password')
    } else if (body?.error !== 'DUPLICATE_APPOINTMENT') {
      ElMessage.error(message)
    }
    return Promise.reject(error)
  }
)

export async function getData<T>(url: string, params?: object): Promise<T> {
  const response = await http.get<ApiBody<T>>(url, { params })
  return response.data.data
}

export async function postData<T>(url: string, body?: unknown): Promise<T> {
  const response = await http.post<ApiBody<T>>(url, body ?? {})
  return response.data.data
}

export async function putData<T>(url: string, body?: unknown): Promise<T> {
  const response = await http.put<ApiBody<T>>(url, body ?? {})
  return response.data.data
}
