# 考勤移动端（BootFather 版，uni-app 经典版钉钉小程序）

由原考勤系统 `attendance-system/mobile` 复制适配而来，对接 BootFather 考勤插件后端
（`bootfather-module-attendance`）。功能不变：钉钉免登、四类申请（请假/加班/出差/补卡）、
我的申请、待我审批、审批详情、部门排班（简化版）。PC 端是 `ui-admin`，移动端只做申请与排班。

## 与旧版的差异（适配要点）

| 项 | 旧考勤系统 | BootFather 版 |
|---|---|---|
| 业务接口基址 | `/api/**` | `/api/v1/plugins/attendance/**` |
| 免登接口 | `POST /api/dingtalk/login` | `POST /api/v1/public/attendance/dingtalk/login` |
| 鉴权头 | `satoken: <裸 token>` | `Authorization: Bearer <token>`（平台 Sa-Token 配置） |
| 响应包装 | 裸数据 | `ApiResponse { code, message, data }`，`api()` 已拆包返回 `data` |
| 自选办理人 | `GET /api/users/select` | `GET /employees` 过滤已关联平台账号（iamUserId），传平台 userId |
| 排班 grid | `groupId=all` + 保存带 `operations` | 不传 groupId（部门范围后端限定），保存只发 year/month/cells |
| 登录态 key | `attendance_token` | `bootfather_attendance_token`（避免同域 H5 串 token） |
| 演示登录 | 无 | 非钉钉环境（H5）显示 mock 登录框，后端 mock 模式下填 userid 即可 |

角色口径不变：免登返回 `user.role` 为 ADMIN / HR / DEPT_MANAGER / EMPLOYEE；
首次免登后端自动建普通员工账号并关联员工档案（无员工档案会报错，先同步人员）。

## 技术路线

- uni-app **经典版**（Vue 3），不是 uni-app x。
- 钉钉小程序走变通办法：`package.json` 里 `uni-app.scripts.mp-dingtalk` 以 `mp-alipay`
  为基准（`UNI_PLATFORM=mp-alipay`，`define: MP-DINGTALK`），产物目录是 `mp-alipay`，
  用支付宝开发者工具选“钉钉小程序”模式打开、关联钉钉开放平台的小程序应用（MiniAppId）后上传。
- 不用 Element Plus（小程序用不了），用 uni-app 自带组件 + uni-ui。
- 不要把任何密钥（AppKey / AppSecret）写进前端代码。

## 页面与接口

| 页面 | 功能 | 接口（基址 `/api/v1/plugins/attendance`） |
|---|---|---|
| pages/login/index | 钉钉免登 / H5 演示登录 | `dd.getAuthCode` → `POST /api/v1/public/attendance/dingtalk/login` |
| pages/my/index | 我的申请（年月下拉） | `GET /approvals?scope=mine&page&size&month=YYYY-MM` |
| pages/apply/index | 新建四类申请 | `POST /approvals`；`GET /leave-types?enabled=true`、`/work-calendar`、`/overtime-policies/effective`、`/flows/{flowCode}/self-select-nodes`、`/employees` |
| pages/pending/index | 待我审批（年月下拉） | `GET /approvals?scope=pending&page&size&month=YYYY-MM` |
| pages/detail/index | 审批详情（通过/驳回） | `GET /approvals/{id}`、`POST /approvals/{id}/approve|reject`、`/overtime-conversions/by-approval/{id}` |
| pages/schedule/index | 部门排班（仅负责人/管理员） | `GET /schedules/grid?year&month`、`POST /schedules/grid` |

## 构建与联调

```bash
npm install
npm run build:h5            # H5 产物 dist/build/h5，开发调试走 vite 代理 /api → localhost:8080
npm run build:mp-dingtalk   # 钉钉小程序产物 dist/build/mp-alipay
npm run dev:h5              # H5 开发服务
```

- H5 联调：后端起在 8080，`npm run dev:h5` 后用演示登录（后端 mock 模式）即可走通申请流程。
- 真机/真钉钉：需要企业内部小程序应用（MiniAppId）、真实 AppKey/AppSecret、
  后端公网 HTTPS 域名；把 `src/utils/config.js` 的 `HOST` 改成该域名，
  并把域名加到钉钉小程序安全域名。后端环境变量见验收清单（`BF_ATT_DINGTALK_*`）。
