// 接口基地址（BootFather 考勤插件）：
// - 业务接口 /api/v1/plugins/attendance/**（需登录，Authorization: Bearer <token>）
// - 钉钉免登公开接口 /api/v1/public/attendance/dingtalk/**（免登/扫码，无需先登录）
// H5 调试时走 vite 代理（相对路径）；小程序运行时没有“代理”概念，真机联调前必须把
// HOST 改成后端公网 HTTPS 域名（如 https://api.example.com），并把该域名加到
// 钉钉小程序的安全域名里。不要把任何密钥（AppKey / AppSecret）写在前端代码里。
export const HOST = ''
export const BASE_URL = HOST + '/api/v1/plugins/attendance'
export const PUBLIC_BASE_URL = HOST + '/api/v1/public/attendance/dingtalk'

// 本地登录态 key（与旧考勤小程序区分，避免同域 H5 调试串 token）
export const TOKEN_KEY = 'bootfather_attendance_token'
export const USER_KEY = 'bootfather_attendance_user'
