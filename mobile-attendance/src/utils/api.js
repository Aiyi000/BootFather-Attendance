import { BASE_URL, PUBLIC_BASE_URL, TOKEN_KEY, USER_KEY } from './config.js'

export function getToken() { return uni.getStorageSync(TOKEN_KEY) || '' }

/** 当前登录用户（免登返回的 user：{ id, username, displayName, role, department, departmentId, employeeId }，
 *  role 为 ADMIN / HR / DEPT_MANAGER / EMPLOYEE，与原考勤系统同口径）。 */
export function getUser() {
  try { return uni.getStorageSync(USER_KEY) || null } catch { return null }
}

/**
 * 请求封装（BootFather 平台口径）：
 * - token 放 `Authorization: Bearer <token>`（平台 Sa-Token 配置 token-name=Authorization、
 *   token-prefix=Bearer；旧考勤系统的 `satoken` 裸 token 头在这里不认）
 * - 响应统一包装 ApiResponse { code, message, data, traceId, timestamp }，code="0" 成功，
 *   本函数直接返回 data，业务代码不用再拆一层
 * - 401：登录过期或未登录，清掉本地登录态，回登录页
 * - options.public=true 时走钉钉免登公开基址（/api/v1/public/attendance/dingtalk）
 */
export function api(path, options = {}) {
  const headers = { 'Content-Type': 'application/json' }
  const token = getToken()
  if (token && !options.public) headers['Authorization'] = 'Bearer ' + token
  const base = options.public ? PUBLIC_BASE_URL : BASE_URL
  return new Promise((resolve, reject) => {
    uni.request({
      url: base + path,
      method: options.method || 'GET',
      header: { ...headers, ...(options.headers || {}) },
      data: options.body,
      success: (res) => {
        if (res.statusCode === 401) {
          uni.removeStorageSync(TOKEN_KEY)
          uni.removeStorageSync(USER_KEY)
          uni.reLaunch({ url: '/pages/login/index' })
          reject(new Error('未登录或登录已过期，请重新登录'))
          return
        }
        const body = res.data
        // 平台统一包装：code 非 "0" 即业务失败（HTTP 可能是 200 也可能是 4xx/5xx）
        if (body && typeof body === 'object' && 'code' in body && 'data' in body) {
          if (String(body.code) === '0') { resolve(body.data ?? null); return }
          reject(new Error(body.message || `请求失败（${body.code}）`))
          return
        }
        if (res.statusCode < 200 || res.statusCode >= 300) {
          const msg = typeof body === 'string'
            ? body
            : (body && (body.message || body.msg)) || `请求失败（${res.statusCode}）`
          reject(new Error(msg))
          return
        }
        resolve(body === undefined || body === '' ? null : body)
      },
      fail: (err) => reject(new Error((err && err.errMsg) || '网络请求失败')),
    })
  })
}

// 本地日期 YYYY-MM-DD。不能用 toISOString()：那是 UTC 时间，东八区凌晨 0–8 点会返回昨天。
export function today(offsetDays = 0) {
  const d = new Date()
  d.setDate(d.getDate() + offsetDays)
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}
