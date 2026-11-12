# 美年大健康体检管理系统 — 接口全量清单（API Inventory）

## 说明

> **⚠️ 时效声明（2026-11-11 更新）**
> 本文档第 202~225 行的「附录 A：空壳 Controller（8 个）」描述的是**清理前**的源码状态。
> 这 8 个空壳 Controller 及其配套的 7 对空 Service、6 个孤儿 Mapper（含 XML）、5 个孤儿 entity、2 个死代码 Form
> **已于 2026-11-11 全部删除**（共 42 个文件）。本次清理**不改变接口总数**——清理前后都是 83 条，
> 因为被删的全是零路由、零引用的空壳。
> 清理记录与验证命令见 [`README.md`](README.md#空壳代码清理记录2026-11-11)。
> 下文其余内容（接口清单、权限码、风险分析）**结论不受影响，依然有效**。

**来源**：本文档由源码静态扫描生成，**不是** Swagger / Knife4j 导出，也不是 Apifox 同步结果。扫描范围：

```
src/main/java/com/mnd/healthhub/front/controller/*.java   （业务端 / 客户小程序）
src/main/java/com/mnd/healthhub/mis/controller/*.java     （管理端 MIS）
src/main/java/com/mnd/healthhub/app/controller/*.java     （App 端调流）
src/main/java/com/mnd/healthhub/socket/MessagePushEndpoint.java  （WebSocket 端点）
```

扫描方式为逐文件读取 + 正则交叉校验（方法级映射注解计数 83 条，与人工逐条核对结果一致）。

**统计口径**

| 项目 | 口径 |
|---|---|
| 计数单位 | 一个「Controller 方法 + 方法级映射注解」= 1 条接口 |
| 是否包含类级 `@RequestMapping` | 不含。类级前缀只作为路径拼接的一部分 |
| 是否包含空壳 Controller | 不含。8 个无注解的空类单列在「附录 A」，不计入 83 |
| 是否包含 WebSocket | 不含。`/websocket/push/message` 不是 HTTP 接口，单列在「附录 B」 |
| 是否合并同路径不同方法 | 不合并。`GET /api/mis/rule` 与 `POST /api/mis/rule` 记为 2 条 |
| 「权限码」列含义 | `ROOT` / `XXX:YYY`（OR）= 需权限；以「—（」开头且注明 `@SaCheckLogin` = 仅需登录；「—（无鉴权）」= 无任何注解、公开可调 |

**关于 `/api` 前缀**：`server.servlet.context-path=/api`（`src/main/resources/application.yaml:56-59`），
且 `server.ssl.enabled=true`（同文件 60-65 行），因此**实际可调用的完整地址是 `https://<host>:8080/api/...`**。
本文档所有路径均已含 `/api` 前缀，可直接被前端拼接调用；但请注意是 **https** 而非 http。

**三端鉴权体系差异**

| 端 | 登录态容器 | 鉴权注解 | 典型权限码 |
|---|---|---|---|
| **mis（管理端）** | Sa-Token 默认 `StpUtil`（登录时 `StpUtil.login(userId, "WEB")`） | `@SaCheckPermission` / `@SaCheckLogin` | `ROOT`、`USER:SELECT`、`GOODS:UPDATE` 等 RBAC 权限码 |
| **front（业务端）** | 自定义 `StpCustomerUtil`（`new StpLogic("customer")`，独立 login type） | `@SaCheckLogin(type = StpCustomerUtil.TYPE)` | 无权限码，只校验客户登录态 |
| **app（App 端）** | — | **无任何鉴权注解** | 无 |

- `StpCustomerUtil.TYPE = "customer"`（`config/satoken/StpCustomerUtil.java:34`），与 mis 的 `StpUtil` 是**两套隔离的会话**：
  front 的 token 拿去调 mis 接口会 401，反之亦然。
- 注解由 `config/SaTokenConfigure.java` 注册的 `SaInterceptor` 对所有 `/**` 生效；**未标注注解的方法不受保护**（拦截器只校验带注解的方法）。
- mis 的 `@SaCheckPermission(value = {"ROOT", "XX:YYY"}, mode = SaMode.OR)` 表示「是 ROOT 超级管理员 **或** 拥有该权限码」，满足其一即放行。
- Token 传递方式：请求头 `satoken`（`sa-token.token-name`，有效期 30 天）。

> ⚠️ 全库共 **17 条接口无任何鉴权注解**（含 3 条支付/退款回调、3 条 mock 支付、mis 登录，以及若干查询接口），
> 逐条列在「附录 C」，请重点复核其中非回调类的公开接口是否符合预期。

---

## 目录

1. 一、系统管理（用户 / 角色 / 部门 / 权限 / 资源模块 / 操作类型）（12 条）
2. 二、体检套餐管理（9 条）
3. 三、商品（业务端商品浏览）（5 条）
4. 四、促销规则（6 条）
5. 五、客户与 IM 客服（9 条）
6. 六、订单与支付（17 条）
7. 七、体检预约（9 条）
8. 八、体检项目执行（2 条）
9. 九、科室流量调控（9 条）
10. 十、体检报告（5 条）
11. 附录 A：空壳 Controller（8 个，0 条接口）
12. 附录 B：WebSocket 端点
13. 附录 C：无鉴权接口清单（17 条）
14. 统计汇总

---

## 一、系统管理（用户 / 角色 / 部门 / 权限 / 资源模块 / 操作类型）

| # | 端 | 方法 | 完整路径 | Controller#方法 | 接口说明（@Operation.summary） | 权限码 | 参数方式 |
|---:|---|---|---|---|---|---|---|
| 1 | 管理端 | `POST` | `/api/mis/user/login` | `SysUserController#login` | 用户登录 | —（**无鉴权**） | @RequestBody |
| 2 | 管理端 | `POST` | `/api/mis/user/logout` | `SysUserController#logout` | 用户退出登录 | —（`@SaCheckLogin` 登录即可） | 无参 |
| 3 | 管理端 | `PUT` | `/api/mis/user/password` | `SysUserController#updatePassword` | 修改密码 | —（`@SaCheckLogin` 登录即可） | @RequestBody |
| 4 | 管理端 | `GET` | `/api/mis/user/list` | `SysUserController#list` | 分页查询 | `ROOT` / `USER:SELECT`（OR） | @ParameterObject |
| 5 | 管理端 | `POST` | `/api/mis/user` | `SysUserController#save` | 新增用户 | `ROOT` / `USER:INSERT`（OR） | @RequestBody |
| 6 | 管理端 | `GET` | `/api/mis/user/{userId}` | `SysUserController#getUserById` | 根据ID查询用户 | `ROOT` / `USER:SELECT`（OR） | @PathVariable |
| 7 | 管理端 | `PUT` | `/api/mis/user` | `SysUserController#update` | 修改用户信息 | `ROOT` / `USER:UPDATE`（OR） | @RequestBody |
| 8 | 管理端 | `DELETE` | `/api/mis/user/batch` | `SysUserController#deleteBatch` | 批量删除用户 | `ROOT` / `USER:DELETE`（OR） | @RequestBody |
| 9 | 管理端 | `PUT` | `/api/mis/user/{userId}` | `SysUserController#dismiss` | 用户离职 | `ROOT` / `USER:UPDATE`（OR） | @PathVariable |
| 10 | 管理端 | `GET` | `/api/mis/user/doctor/profile` | `SysUserController#getDoctorProfile` | 查询医生个人信息 | —（`@SaCheckLogin` 登录即可） | 无参 |
| 11 | 管理端 | `GET` | `/api/mis/role` | `SysRoleController#list` | 查询所有角色 | —（**无鉴权**） | 无参 |
| 12 | 管理端 | `GET` | `/api/mis/dept` | `SysDeptController#list` | 获取所有部门 | —（**无鉴权**） | 无参 |

## 二、体检套餐管理

| # | 端 | 方法 | 完整路径 | Controller#方法 | 接口说明（@Operation.summary） | 权限码 | 参数方式 |
|---:|---|---|---|---|---|---|---|
| 13 | 管理端 | `GET` | `/api/mis/goods/list` | `MedExamPackageController#list` | 分页查询套餐列表 | `ROOT` / `GOODS:SELECT`（OR） | @ParameterObject |
| 14 | 管理端 | `POST` | `/api/mis/goods` | `MedExamPackageController#save` | 新增体检套餐 | `ROOT` / `GOODS:INSERT`（OR） | @RequestBody |
| 15 | 管理端 | `GET` | `/api/mis/goods/{id}` | `MedExamPackageController#getById` | 根据ID查询体检套餐详情 | `ROOT` / `GOODS:SELECT`（OR） | @PathVariable |
| 16 | 管理端 | `PUT` | `/api/mis/goods` | `MedExamPackageController#update` | 更新体检套餐 | `ROOT` / `GOODS:UPDATE`（OR） | @RequestBody |
| 17 | 管理端 | `PUT` | `/api/mis/goods/{id}/status/{status}` | `MedExamPackageController#updateStatus` | 更新体检套餐状态 | `ROOT` / `GOODS:UPDATE`（OR） | @PathVariable, @PathVariable |
| 18 | 管理端 | `POST` | `/api/mis/goods/images` | `MedExamPackageController#uploadImage` | 上传体检套餐封面图片 | `ROOT` / `GOODS:UPDATE` / `GOODS:INSERT`（OR） | MultipartFile |
| 19 | 管理端 | `POST` | `/api/mis/goods/{id}/examItems` | `MedExamPackageController#uploadExamItems` | 上传检查项目数据 | `ROOT` / `GOODS:UPDATE` / `GOODS:INSERT`（OR） | @PathVariable, MultipartFile |
| 20 | 管理端 | `GET` | `/api/mis/goods/{id}/examItems` | `MedExamPackageController#downloadExamItems` | 下载体检项目文档 | `ROOT` / `GOODS:SELECT` / `GOODS:UPDATE` / `GOODS:INSERT`（OR） | @PathVariable, HttpServletResponse |
| 21 | 管理端 | `DELETE` | `/api/mis/goods/batch` | `MedExamPackageController#deleteBatch` | 批量删除体检套餐 | `ROOT` / `GOODS:DELETE`（OR） | @RequestBody |

## 三、商品（业务端商品浏览）

| # | 端 | 方法 | 完整路径 | Controller#方法 | 接口说明（@Operation.summary） | 权限码 | 参数方式 |
|---:|---|---|---|---|---|---|---|
| 22 | 业务端 | `GET` | `/api/front/goods/list` | `GoodsController#list` | 查询商品列表 | —（**无鉴权**） | @ParameterObject |
| 23 | 业务端 | `GET` | `/api/front/goods/{id}` | `GoodsController#getById` | 根据ID查询商品 | —（**无鉴权**） | @PathVariable |
| 24 | 业务端 | `POST` | `/api/front/goods/top4` | `GoodsController#getTop4` | 查询热门商品 | —（**无鉴权**） | @RequestBody |
| 25 | 业务端 | `GET` | `/api/front/goods/snapshot` | `GoodsController#getBySnapshotIdForFront` | 业务端查询商品快照 | —（`@SaCheckLogin` 客户登录） | @ParameterObject |
| 26 | 业务端 | `GET` | `/api/front/goods/mis/snapshot` | `GoodsController#getBySnapshotIdForMis` | mis端查询商品快照 | —（`@SaCheckLogin` 登录即可） | @ParameterObject |

## 四、促销规则

| # | 端 | 方法 | 完整路径 | Controller#方法 | 接口说明（@Operation.summary） | 权限码 | 参数方式 |
|---:|---|---|---|---|---|---|---|
| 27 | 管理端 | `GET` | `/api/mis/rule/list` | `PromotionRuleController#list` | 查询促销规则下拉列表 | `ROOT` / `RULE:SELECT`（OR） | 无参 |
| 28 | 管理端 | `GET` | `/api/mis/rule/page` | `PromotionRuleController#pageQuery` | 查询促销规则分页列表 | `ROOT` / `RULE:SELECT`（OR） | @ParameterObject |
| 29 | 管理端 | `GET` | `/api/mis/rule` | `PromotionRuleController#getById` | 查询规则详情 | `ROOT` / `RULE:SELECT`（OR） | @ParameterObject |
| 30 | 管理端 | `POST` | `/api/mis/rule` | `PromotionRuleController#save` | 新增促销规则 | `ROOT` / `RULE:INSERT`（OR） | @RequestBody |
| 31 | 管理端 | `PUT` | `/api/mis/rule` | `PromotionRuleController#update` | 修改规则 | `ROOT` / `RULE:UPDATE`（OR） | @RequestBody |
| 32 | 管理端 | `DELETE` | `/api/mis/rule` | `PromotionRuleController#delete` | 删除规则 | `ROOT` / `RULE:DELETE`（OR） | @ParameterObject |

## 五、客户与 IM 客服

| # | 端 | 方法 | 完整路径 | Controller#方法 | 接口说明（@Operation.summary） | 权限码 | 参数方式 |
|---:|---|---|---|---|---|---|---|
| 33 | 业务端 | `POST` | `/api/front/customer/sms-codes` | `CustomerController#getSmsCode` | 获取短信验证码 | —（**无鉴权**） | @RequestBody |
| 34 | 业务端 | `POST` | `/api/front/customer/login` | `CustomerController#login` | 手机号登录 | —（**无鉴权**） | @RequestBody |
| 35 | 业务端 | `GET` | `/api/front/customer/auth/status` | `CustomerController#getAuthStatus` | 获取登录状态 | —（**无鉴权**） | 无参 |
| 36 | 业务端 | `DELETE` | `/api/front/customer/auth/session` | `CustomerController#logout` | 退出登录 | —（`@SaCheckLogin` 客户登录） | 无参 |
| 37 | 业务端 | `GET` | `/api/front/customer/summary` | `CustomerController#getSummary` | 获取客户摘要 | —（**无鉴权**） | 无参 |
| 38 | 业务端 | `PUT` | `/api/front/customer` | `CustomerController#update` | 更新客户信息 | —（`@SaCheckLogin` 客户登录） | @RequestBody |
| 39 | 业务端 | `GET` | `/api/front/customer/im/account` | `CustomerImController#createAccount` | 创建或获取客户IM账号 | —（`@SaCheckLogin` 客户登录） | 无参 |
| 40 | 管理端 | `GET` | `/api/mis/customer/summary` | `CustomerController#summary` | 查询客户摘要信息 | `ROOT` / `CUSTOMER:SELECT` / `ORDER:SELECT`（OR） | @ParameterObject |
| 41 | 管理端 | `GET` | `/api/mis/customer/im/account` | `CrmCustomerImController#getServiceAccount` | 为客服专员颁发登录凭证 | `ROOT` / `CUSTOMER_IM:SELECT`（OR） | 无参 |

## 六、订单与支付

| # | 端 | 方法 | 完整路径 | Controller#方法 | 接口说明（@Operation.summary） | 权限码 | 参数方式 |
|---:|---|---|---|---|---|---|---|
| 42 | 业务端 | `POST` | `/api/front/order` | `TradeOrderController#createPayment` | 创建交易订单 | —（`@SaCheckLogin` 客户登录） | @RequestBody |
| 43 | 业务端 | `GET` | `/api/front/order/list` | `TradeOrderController#getOrderList` | 查询用户订单列表 | —（`@SaCheckLogin` 客户登录） | @ParameterObject |
| 44 | 业务端 | `GET` | `/api/front/order/payment-result` | `TradeOrderController#getPaymentResult` | 查询支付结果 | —（`@SaCheckLogin` 客户登录） | @RequestParam |
| 45 | 业务端 | `GET` | `/api/front/order/pay` | `TradeOrderController#prepay` | 未付款订单重新发起支付 | —（`@SaCheckLogin` 客户登录） | @RequestParam |
| 46 | 业务端 | `PUT` | `/api/front/order/close` | `TradeOrderController#close` | 取消未支付订单 | —（`@SaCheckLogin` 客户登录） | @RequestBody |
| 47 | 业务端 | `PUT` | `/api/front/order/refund` | `TradeOrderController#refund` | 申请退款 | —（`@SaCheckLogin` 客户登录） | @RequestBody |
| 48 | 业务端 | `POST` | `/api/front/order/refund/notify` | `TradeOrderController#refundNotify` | 退款结果通知 | —（**无鉴权**） | HttpServletRequest |
| 49 | 业务端 | `POST` | `/api/front/pay/create` | `PayController#create` | 创建支付订单 | —（`@SaCheckLogin` 客户登录） | @RequestBody |
| 50 | 业务端 | `GET` | `/api/front/pay/result` | `PayController#result` | 查询支付结果 | —（**无鉴权**） | @RequestParam |
| 51 | 业务端 | `POST` | `/api/front/pay/notify` | `PayController#notify` | 支付结果通知 | —（**无鉴权**） | HttpServletRequest |
| 52 | 业务端 | `POST` | `/api/front/pay/mock/notify/{outTradeNo}` | `MockPayController#mockPay` | 模拟用户支付成功 | —（**无鉴权**） | @PathVariable |
| 53 | 业务端 | `GET` | `/api/front/pay/mock/preview/{outTradeNo}` | `MockPayController#preview` | 预览模拟回调报文 | —（**无鉴权**） | @PathVariable |
| 54 | 业务端 | `POST` | `/api/front/pay/mock/refund/{outTradeNo}` | `MockPayController#mockRefund` | 模拟退款成功 | —（**无鉴权**） | @PathVariable |
| 55 | 管理端 | `GET` | `/api/mis/order/list` | `TradeOrderController#list` | 查询订单列表 | `ROOT` / `ORDER:SELECT`（OR） | @ParameterObject |
| 56 | 管理端 | `POST` | `/api/mis/order/sync-results` | `TradeOrderController#syncPaymentResults` | 同步订单结果 | `ROOT` / `ORDER:UPDATE`（OR） | @RequestBody |
| 57 | 管理端 | `DELETE` | `/api/mis/order/{id}` | `TradeOrderController#delete` | 删除订单 | `ROOT` | @PathVariable |
| 58 | 管理端 | `POST` | `/api/mis/order/refund/offline` | `TradeOrderController#refundOffline` | 线下退款 | `ROOT` / `ORDER:UPDATE`（OR） | @RequestBody |

## 七、体检预约

| # | 端 | 方法 | 完整路径 | Controller#方法 | 接口说明（@Operation.summary） | 权限码 | 参数方式 |
|---:|---|---|---|---|---|---|---|
| 59 | 业务端 | `POST` | `/api/front/appointment` | `AppointmentController#createAppointment` | 预约服务 | —（`@SaCheckLogin` 客户登录） | @RequestBody |
| 60 | 业务端 | `GET` | `/api/front/appointment/list` | `AppointmentController#getAppointmentList` | 查询预约列表 | —（`@SaCheckLogin` 客户登录） | @ParameterObject |
| 61 | 管理端 | `GET` | `/api/mis/appointment` | `AppointmentController#getByOrderId` | 根据订单ID查询预约信息 | `ROOT` / `APPOINTMENT:SELECT`（OR） | @ParameterObject |
| 62 | 管理端 | `GET` | `/api/mis/appointment/list` | `AppointmentController#getAppointmentList` | 分页查询预约列表 | `ROOT` / `APPOINTMENT:SELECT`（OR） | @ParameterObject |
| 63 | 管理端 | `GET` | `/api/mis/appointment/info` | `AppointmentController#getAppointmentInfo` | 根据预约编号查询预约信息 | `ROOT` / `APPOINTMENT:SELECT`（OR） | @ParameterObject |
| 64 | 管理端 | `GET` | `/api/mis/appointment/today/status` | `AppointmentController#hasAppointmentInToday` | 查询用户今日是否有预约 | `ROOT` / `APPOINTMENT:SELECT`（OR） | @ParameterObject |
| 65 | 管理端 | `PUT` | `/api/mis/appointment/checkin` | `AppointmentController#checkin` | 用户签到 | `ROOT` / `APPOINTMENT:UPDATE`（OR） | @RequestBody |
| 66 | 管理端 | `GET` | `/api/mis/appointment/guidance-info` | `AppointmentController#loadGuidanceInfo` | 加载导诊信息 | `ROOT` / `APPOINTMENT:SELECT`（OR） | @ParameterObject |
| 67 | 管理端 | `DELETE` | `/api/mis/appointment` | `AppointmentController#removeByIds` | 根据预约ID数组删除预约 | `ROOT` / `APPOINTMENT:DELETE`（OR） | @RequestBody |

## 八、体检项目执行

| # | 端 | 方法 | 完整路径 | Controller#方法 | 接口说明（@Operation.summary） | 权限码 | 参数方式 |
|---:|---|---|---|---|---|---|---|
| 68 | 管理端 | `POST` | `/api/mis/checkup` | `CheckupController#listCheckup` | 查询体检项目 | `ROOT` / `CHECKUP:SELECT`（OR） | @ParameterObject |
| 69 | 管理端 | `POST` | `/api/mis/checkup/result` | `CheckupController#addResult` | 添加或更新体检结果 | `ROOT` / `CHECKUP:INSERT` / `CHECKUP:UPDATE`（OR） | @RequestBody |

## 九、科室流量调控

| # | 端 | 方法 | 完整路径 | Controller#方法 | 接口说明（@Operation.summary） | 权限码 | 参数方式 |
|---:|---|---|---|---|---|---|---|
| 70 | 管理端 | `GET` | `/api/mis/flow-regulation` | `FlowRegulationController#getFlowRegulationMode` | 获取流量调控模式 | —（`@SaCheckLogin` 登录即可） | 无参 |
| 71 | 管理端 | `PUT` | `/api/mis/flow-regulation/mode` | `FlowRegulationController#switchFlowRegulation` | 切换分流模式 | `ROOT` / `FLOW_REGULATION:UPDATE`（OR） | @RequestBody |
| 72 | 管理端 | `GET` | `/api/mis/flow-regulation/list` | `FlowRegulationController#pageQuery` | 分页查询流量调控列表 | `ROOT` / `FLOW_REGULATION:SELECT`（OR） | @ParameterObject |
| 73 | 管理端 | `GET` | `/api/mis/flow-regulation/config` | `FlowRegulationController#findById` | 根据ID查询科室流量配置 | `ROOT` / `FLOW_REGULATION:SELECT`（OR） | @ParameterObject |
| 74 | 管理端 | `POST` | `/api/mis/flow-regulation` | `FlowRegulationController#updateFlowRegulationMode` | 更新流量调控配置 | `ROOT` / `FLOW_REGULATION:INSERT`（OR） | @RequestBody |
| 75 | 管理端 | `PUT` | `/api/mis/flow-regulation` | `FlowRegulationController#update` | 更新科室流量配置 | `ROOT` / `FLOW_REGULATION:UPDATE`（OR） | @RequestBody |
| 76 | 管理端 | `DELETE` | `/api/mis/flow-regulation` | `FlowRegulationController#removeByIds` | 删除分流规则 | `ROOT` / `FLOW_REGULATION:DELETE`（OR） | @RequestBody |
| 77 | 管理端 | `GET` | `/api/mis/flow-regulation/dept-names` | `FlowRegulationController#findDepartmentNames` | 获取科室名称 | —（`@SaCheckLogin` 登录即可） | 无参 |
| 78 | App 端 | `GET` | `/api/app/flowRegulation/recommendations` | `FlowRegulationController#findRecommendations` | 获取推荐科室列表 | —（**无鉴权**） | 无参 |

## 十、体检报告

| # | 端 | 方法 | 完整路径 | Controller#方法 | 接口说明（@Operation.summary） | 权限码 | 参数方式 |
|---:|---|---|---|---|---|---|---|
| 79 | 管理端 | `GET` | `/api/mis/report/list` | `MedExamReportController#getReportList` | 分页查询体检报告列表 | `ROOT` / `CHECKUP_REPORT:SELECT`（OR） | @ParameterObject |
| 80 | 管理端 | `POST` | `/api/mis/report` | `MedExamReportController#createReport` | 生成体检报告 | `ROOT` / `CHECKUP_REPORT:CREATE`（OR） | @RequestBody |
| 81 | 管理端 | `GET` | `/api/mis/report/download` | `MedExamReportController#downloadReport` | 下载体检报告 | `ROOT` / `CHECKUP_REPORT:SELECT`（OR） | @RequestParam, @RequestParam, HttpServletResponse |
| 82 | 管理端 | `POST` | `/api/mis/report/waybill` | `MedExamReportController#recognizeWaybill` | 识别快递运单 | `ROOT` / `CHECKUP_REPORT:UPDATE`（OR） | MultipartFile |
| 83 | 管理端 | `PUT` | `/api/mis/report/waybill/save` | `MedExamReportController#saveWaybill` | 保存运单信息 | `ROOT` / `CHECKUP_REPORT:UPDATE`（OR） | @RequestBody |

## 附录 A：空壳 Controller（8 个，0 条接口）—— ⚠️ 已全部删除（2026-11-11）

> 下表记录的是清理前的状态，保留作历史参考。这些文件现已不存在。

`mis/controller` 下有以下 8 个类：**只有 `package` 声明和一个空类体，没有任何 Spring 注解、没有 `@RequestMapping`、没有任何方法**。
它们不会被 Spring 注册为 Bean，**不产生任何 HTTP 路由**，因此不计入 83 条接口。

| # | 文件 | 类内容 | 对应 Service 接口 | Service 是否有方法 |
|---:|---|---|---|---|
| 1 | `CrmCustomerController.java` | `public class CrmCustomerController { }` | `CrmCustomerService` | —（空接口） |
| 2 | `CrmCustomerLocationController.java` | `public class CrmCustomerLocationController { }` | `CrmCustomerLocationService` | —（空接口） |
| 3 | `MedDepartmentFlowController.java` | `public class MedDepartmentFlowController { }` | `MedDepartmentFlowService` | —（空接口） |
| 4 | `RecoverYourDataInfoController.java` | `public class RecoverYourDataInfoController { }` | `RecoverYourDataInfoService` | —（空接口） |
| 5 | `SysConfigController.java` | `public class SysConfigController { }` | `SysConfigService` | ✅ 2 个方法（被 FlowRegulationController 复用） |
| 6 | `SysOperationTypeController.java` | `public class SysOperationTypeController { }` | `SysOperationTypeService` | —（空接口） |
| 7 | `SysPermissionController.java` | `public class SysPermissionController { }` | `SysPermissionService` | —（空接口） |
| 8 | `SysResourceModuleController.java` | `public class SysResourceModuleController { }` | `SysResourceModuleService` | —（空接口） |

**结论**：这 8 个类对应「权限管理 / 资源模块 / 操作类型 / 部门体检流量 / 客户档案 / 客户定位 / 数据恢复 / 系统配置」
这一整批**规划中但未实现**的功能。其中 7 个配套的 Service 接口（`CrmCustomerService`、`CrmCustomerLocationService`、
`MedDepartmentFlowService`、`RecoverYourDataInfoService`、`SysOperationTypeService`、`SysPermissionService`、
`SysResourceModuleService`）**同样是完全空的接口**（没有任何方法声明），Impl 也是空实现。
git 记录可佐证：这些文件最后一次变更是 `8d091cc 部门管理和角色管理没有完成(先留着到时候完成)`。

> 影响：由于 `SysPermissionController` / `SysResourceModuleController` 为空，**权限码目前没有任何管理接口可以维护**，
> 只能靠数据库直接写入 `sys_permission` 之类的表；`ROOT` 与 29 个业务权限码的授权链路在 API 层是缺失的。

## 附录 B：WebSocket 端点

| 项 | 值 |
|---|---|
| 类 | `socket/MessagePushEndpoint`（`@ServerEndpoint` + `@Component`） |
| 路径 | `/websocket/push/message` |
| 完整地址 | `wss://<host>:8080/api/websocket/push/message`（同样受 context-path 与 SSL 影响） |
| 注册方式 | `config/WebSocketConfig` 的 `ServerEndpointExporter` Bean |
| 会话超时 | 30 分钟（`SESSION_TIMEOUT`） |
| 鉴权 | 连接时不鉴权；**首帧需发送 register 消息**携带 `identity` + `token` 完成绑定 |

客户端注册报文：

```json
{
  "opt": "register",
  "identity": "customer",
  "token": "<satoken 的值>"
}
```

- `identity=customer` → 用 `StpCustomerUtil.getLoginIdByToken(token)` 解析，存储 key 为 `customer_<id>`；
- `identity` 为其他任意值 → 走 `StpUtil.getLoginIdByToken(token)`，存储 key 为 `user_<id>`；
- `opt=ping` 为心跳，直接忽略；其他 `opt` 打 warn 后忽略；
- 同一用户重复连接会关闭旧连接（`SESSION_MAP.put` 返回的旧 Session 被 close）。

服务端推送入口：`MessagePushEndpoint.sendInfo(String message, String userId)`（静态方法）。

> 注意：该端点为**单机内存实现**（`ConcurrentHashMap`），多实例部署时跨节点推送不生效，且实例重启后连接全部丢失。

## 附录 C：无鉴权接口清单（17 条）

以下接口**既无 `@SaCheckLogin` 也无 `@SaCheckPermission`**，任何人都可调用（`SaInterceptor` 只校验带注解的方法）。
其中回调类是设计如此（微信服务器回调，靠验签保证安全），其余请逐条确认。

| # | 端 | 方法 | 完整路径 | 说明 | 分类 |
|---:|---|---|---|---|---|
| 1 | 业务端 | `GET` | `/api/front/customer/auth/status` | 获取登录状态 | ✅ 登录前接口（设计如此） |
| 2 | 业务端 | `POST` | `/api/front/customer/login` | 手机号登录 | ✅ 登录前接口（设计如此） |
| 3 | 业务端 | `POST` | `/api/front/customer/sms-codes` | 获取短信验证码 | ✅ 登录前接口（设计如此） |
| 4 | 业务端 | `GET` | `/api/front/customer/summary` | 获取客户摘要 | ⚠️ **公开查询，建议复核** |
| 5 | 业务端 | `GET` | `/api/front/goods/list` | 查询商品列表 | ⚠️ **公开查询，建议复核** |
| 6 | 业务端 | `POST` | `/api/front/goods/top4` | 查询热门商品 | ⚠️ **公开查询，建议复核** |
| 7 | 业务端 | `GET` | `/api/front/goods/{id}` | 根据ID查询商品 | ⚠️ **公开查询，建议复核** |
| 8 | 业务端 | `POST` | `/api/front/order/refund/notify` | 退款结果通知 | ✅ 回调（验签保护，设计如此） |
| 9 | 业务端 | `POST` | `/api/front/pay/mock/notify/{outTradeNo}` | 模拟用户支付成功 | ⚠️ mock 支付（仅 `pay.mode=mock` 时注册） |
| 10 | 业务端 | `GET` | `/api/front/pay/mock/preview/{outTradeNo}` | 预览模拟回调报文 | ⚠️ mock 支付（仅 `pay.mode=mock` 时注册） |
| 11 | 业务端 | `POST` | `/api/front/pay/mock/refund/{outTradeNo}` | 模拟退款成功 | ⚠️ mock 支付（仅 `pay.mode=mock` 时注册） |
| 12 | 业务端 | `POST` | `/api/front/pay/notify` | 支付结果通知 | ✅ 回调（验签保护，设计如此） |
| 13 | 业务端 | `GET` | `/api/front/pay/result` | 查询支付结果 | ⚠️ **公开查询，建议复核** |
| 14 | 管理端 | `GET` | `/api/mis/dept` | 获取所有部门 | ⚠️ **公开查询，建议复核** |
| 15 | 管理端 | `GET` | `/api/mis/role` | 查询所有角色 | ⚠️ **公开查询，建议复核** |
| 16 | 管理端 | `POST` | `/api/mis/user/login` | 用户登录 | ✅ 登录前接口（设计如此） |
| 17 | App 端 | `GET` | `/api/app/flowRegulation/recommendations` | 获取推荐科室列表 | ⚠️ **公开查询，建议复核** |

统计：front 13 条、mis 3 条、app 1 条，合计 17 条。

分类计数：登录前接口 4 条、支付/退款回调 2 条、mock 支付 3 条、**无保护的业务查询 8 条**。

需重点复核的 8 条（非登录、非回调、非 mock）：

| 接口 | 风险点 |
|---|---|
| `GET /api/front/customer/summary` | 无注解，但实现内部调用 `StpCustomerUtil.getLoginIdAsInt()`，**未登录会抛异常**，等效受保护；属注解漏写 |
| `GET /api/front/goods/list` | 商品列表完全公开（通常可接受，需产品确认） |
| `POST /api/front/goods/top4` | 热门商品完全公开（通常可接受） |
| `GET /api/front/goods/{id}` | 商品详情完全公开（通常可接受） |
| `GET /api/front/pay/result` | ⚠️ **无登录校验、也不校验订单归属**；只要知道 `outTradeNo` 即可查到任意订单的金额、状态、微信交易号。同类接口 `GET /api/front/order/payment-result` 却是带登录且校验归属的，两者不一致 |
| `GET /api/mis/dept` | ⚠️ 管理端数据，**未登录即可拉取全部部门** |
| `GET /api/mis/role` | ⚠️ 管理端数据，**未登录即可拉取全部角色** |
| `GET /api/app/flowRegulation/recommendations` | 调流推荐数据公开；结合下文「空实现」说明，数据依赖 Redis 预置 |

## 统计汇总

### 1. 总接口数

| 项目 | 数量 |
|---|---:|
| **HTTP 接口总数** | **83** |
| WebSocket 端点（不计入） | 1 |
| 空壳 Controller（不计入） | 8 个 / 0 条接口 —— **已于 2026-11-11 删除** |

### 2. 各端接口数

| 端 | 包路径 | 接口数 | 占比 |
|---|---|---:|---:|
| 业务端 | `front/controller` | 27 | 32.5% |
| 管理端 | `mis/controller` | 55 | 66.3% |
| App 端 | `app/controller` | 1 | 1.2% |
| **合计** | — | **83** | 100% |

> mis 端的 55 条里有 12 条属于系统管理（用户 10 + 角色 1 + 部门 1）。

### 3. HTTP 方法分布

| 方法 | 数量 | 占比 |
|---|---:|---:|
| `GET` | 39 | 47.0% |
| `POST` | 24 | 28.9% |
| `PUT` | 13 | 15.7% |
| `DELETE` | 7 | 8.4% |
| **合计** | **83** | 100% |

方法 × 端交叉：

| 方法 | front | mis | app |
|---|---:|---:|---:|
| `GET` | 13 | 25 | 1 |
| `POST` | 10 | 14 | 0 |
| `PUT` | 3 | 10 | 0 |
| `DELETE` | 1 | 6 | 0 |

### 4. 去重权限码清单（按模块归组）

共 **29 个业务权限码**，外加 1 个超级权限 `ROOT`（出现 47 次，与任一业务码 `OR` 关系）。
所有权限码均由 mis 端 `@SaCheckPermission(value = {"ROOT", "XXX"}, mode = SaMode.OR)` 使用；
**front 与 app 端不使用权限码**。

| 模块 | 权限码前缀 | SELECT | INSERT | UPDATE | DELETE | CREATE | 小计 |
|---|---|:---:|:---:|:---:|:---:|:---:|---:|
| 体检预约 | `APPOINTMENT` | ✅ | — | ✅ | ✅ | — | 3 |
| 体检项目执行 | `CHECKUP` | ✅ | ✅ | ✅ | — | — | 3 |
| 体检报告 | `CHECKUP_REPORT` | ✅ | — | ✅ | — | ✅ | 3 |
| 客户管理 | `CUSTOMER` | ✅ | — | — | — | — | 1 |
| 客户 IM 客服 | `CUSTOMER_IM` | ✅ | — | — | — | — | 1 |
| 科室流量调控 | `FLOW_REGULATION` | ✅ | ✅ | ✅ | ✅ | — | 4 |
| 体检套餐 / 商品 | `GOODS` | ✅ | ✅ | ✅ | ✅ | — | 4 |
| 交易订单 | `ORDER` | ✅ | — | ✅ | — | — | 2 |
| 促销规则 | `RULE` | ✅ | ✅ | ✅ | ✅ | — | 4 |
| 系统用户 | `USER` | ✅ | ✅ | ✅ | ✅ | — | 4 |
| **合计** | — | | | | | | **29** |

完整权限码（可直接用于给角色授权）：

```
体检预约: APPOINTMENT:DELETE, APPOINTMENT:SELECT, APPOINTMENT:UPDATE
体检项目执行: CHECKUP:INSERT, CHECKUP:SELECT, CHECKUP:UPDATE
体检报告: CHECKUP_REPORT:CREATE, CHECKUP_REPORT:SELECT, CHECKUP_REPORT:UPDATE
客户管理: CUSTOMER:SELECT
客户 IM 客服: CUSTOMER_IM:SELECT
科室流量调控: FLOW_REGULATION:DELETE, FLOW_REGULATION:INSERT, FLOW_REGULATION:SELECT, FLOW_REGULATION:UPDATE
体检套餐 / 商品: GOODS:DELETE, GOODS:INSERT, GOODS:SELECT, GOODS:UPDATE
交易订单: ORDER:SELECT, ORDER:UPDATE
促销规则: RULE:DELETE, RULE:INSERT, RULE:SELECT, RULE:UPDATE
系统用户: USER:DELETE, USER:INSERT, USER:SELECT, USER:UPDATE
ROOT: 超级权限，命中则跳过所有权限校验
```

### 5. 按 Controller 分布

| 端 | Controller | 接口数 | 类级前缀 |
|---|---|---:|---|
| 业务端 | `TradeOrderController` | 7 | `/front/order` |
| 业务端 | `CustomerController` | 6 | `/front/customer` |
| 业务端 | `GoodsController` | 5 | `/front/goods` |
| 业务端 | `MockPayController` | 3 | `/front/pay/mock` |
| 业务端 | `PayController` | 3 | `/front/pay` |
| 业务端 | `AppointmentController` | 2 | `/front/appointment` |
| 业务端 | `CustomerImController` | 1 | `/front/customer/im` |
| 管理端 | `SysUserController` | 10 | `/mis/user` |
| 管理端 | `MedExamPackageController` | 9 | `/mis/goods` |
| 管理端 | `FlowRegulationController` | 8 | `/mis/flow-regulation` |
| 管理端 | `AppointmentController` | 7 | `/mis/appointment` |
| 管理端 | `PromotionRuleController` | 6 | `/mis/rule` |
| 管理端 | `MedExamReportController` | 5 | `/mis/report` |
| 管理端 | `TradeOrderController` | 4 | `/mis/order` |
| 管理端 | `CheckupController` | 2 | `/mis/checkup` |
| 管理端 | `CrmCustomerImController` | 1 | `/mis/customer/im` |
| 管理端 | `CustomerController` | 1 | `/mis/customer` |
| 管理端 | `SysDeptController` | 1 | `/mis/dept` |
| 管理端 | `SysRoleController` | 1 | `/mis/role` |
| App 端 | `FlowRegulationController` | 1 | `/app/flowRegulation` |

### 6. 统计数字自校验

| 校验项 | 结果 |
|---|---|
| 方法级映射注解计数（grep） | 83 |
| 本文档收录接口行数 | 83 |
| 各端之和 27 + 55 + 1 | 83 |
| 各方法之和 39 + 24 + 13 + 7 | 83 |
| `(方法, 路径)` 重复项 | 0（无重复路由） |


---

## 附录 D：盘点中发现的问题

### D1. 文档 / 教程口径与代码不符

| # | 现象 | 证据 |
|---:|---|---|
| 1 | **mis Controller 数量与任务书的「14 个」不符**：清理前 28 个文件（20 个有映射，8 个空壳）；清理后 12 个，全部有映射 | `ls mis/controller/*.java` |
| 2 | 任务书列出的 mis Controller 名单中，`MedDepartmentFlow`、`SysConfig`、`SysPermission`、`SysResourceModule`、`SysOperationType`、`RecoverYourDataInfo`、`CrmCustomer`、`CrmCustomerLocation` 这 8 个**在代码里是空类**（已于 2026-11-11 删除） | 见附录 A |
| 3 | 任务书未提到 `CrmCustomerImController`、`CheckupController`、`CustomerController` 之外的 mis 客户相关类，实际 `CrmCustomerImController` 有 1 条接口 | `mis/controller/CrmCustomerImController.java:26` |
| 4 | **Knife4j / Swagger 文档不会显示 App 端接口**：`knife4j.group.default.api-rule-resources` 只配了 `front.controller` 与 `mis.controller`，**漏了 `app.controller`** | `application.yaml:109-112` |
| 5 | 注释与注释代码中出现的路径均**不带 `/api` 前缀**（如 `POST /front/pay/notify`、`PUT /front/order/refund`），照抄会 404 | `MockPayController.java:53,61,65`、`PayCallbackRequest.java:10` |

> 第 4 条的实际影响：打开 `https://127.0.0.1:8080/api/doc.html` 看不到 `/api/app/flowRegulation/recommendations`，容易误判为「App 端没有接口」。本文档补全了这 1 条。

### D2. 代码存在但疑似空实现 / 未接线

| # | 位置 | 现象 | 判定 |
|---:|---|---|---|
| 1 | ~~8 个空壳 Controller + 7 个空 Service 接口~~ | 类体为空，无任何方法 | **确认空实现，已于 2026-11-11 删除** |
| 2 | `mis/service/Impl/SysConfigServiceImpl` | 只有 2 个方法（`getFlowRegulationMode` / `setConfigValue`），且**只被 `FlowRegulationController` 借用**；`SysConfigController` 本身是空壳 | **部分实现**：配置读写能力存在，但没有独立的系统配置管理接口 |
| 3 | `mis/service/Impl/AppointmentServiceImpl#checkin`（`:150`） | 依赖腾讯云人脸比对 `faceAuthUtil.verifyFaceModel(...)`，密钥走环境变量 `tencent.cloud.secretId/secretKey` | **真实实现但强外部依赖**：未配密钥时签到接口必然失败 |
| 4 | `app/service/impl/FlowRegulationServiceImpl#getRecommendations` | 只从 Redis 列表 `flow_regulation` 读取，列表为空时返回空数组 + warn | **依赖旁路写入**：数据由 `schedule/FlowRegulationSchedule` 与 `async/AsyncInitWork` 灌入，接口自身不计算 |
| 5 | `mis/controller/CheckupController#addResult` | `doctorId` 取自 token，但 `doctorName` 由客户端 `@RequestBody` 传入 | **可伪造隐患**：医生姓名与登录身份可不一致 |
| 6 | `mis/controller/MedExamReportController#downloadReport` | 文件名由客户端 `name` 参数拼接（有中文正则校验），`fileUrl` 直接透传给 MinIO | **路径可控**：`fileUrl` 无白名单校验，可读取桶内任意对象 |
| 7 | `front/service/Impl/AppointmentServiceImpl:223`、`MedExamReportServiceImpl:158` | `TODO` 注释：写入补充表 / 告警通知 | **明确的未完成项** |
| 8 | `mis/controller/form/FinishExamForm` | 定义完整但**无任何 Controller 引用**（仅自身出现） | **死代码**：说明「完成体检」接口（`updateAppointmentStatus`）尚未开放 HTTP 入口 |
| 9 | `mis/controller/form/GetPaymentResultForm`（front 包） | 同样无引用 | **死代码** |
| 10 | `MessagePushEndpoint` | 单机 `ConcurrentHashMap` 存连接 | **不可水平扩展**：多实例部署跨节点推送失效 |

### D3. 路由层面的边界情况（已核实，不影响调用）

| 现象 | 说明 |
|---|---|
| 5 处方法级映射**无前导斜杠**（mis 端 1+3+1：`@GetMapping("list")`、`@GetMapping("{id}")` 等） | Spring 会自动补齐分隔符，最终路径正常，本文档已按正确结果拼接 |
| `GET /api/mis/appointment` 与 `DELETE /api/mis/appointment` 同路径不同方法 | 不冲突 |
| `GET /api/mis/user/list` 与 `GET /api/mis/user/{userId}` 在**类型上**可能冲突 | Spring 优先精确匹配字面量 `/list`，仅当传入非数字的 userId 时才会落到 `{userId}` 并在类型转换处报错，属可接受行为 |
| `GET /api/front/goods/mis/snapshot` 挂在 **front 包**下 | 路径含 `mis` 但类属 front，`@SaCheckLogin` 走的是默认 `StpUtil`（mis 会话），是刻意设计的「mis 从前端控制器取数据」 |

### D4. 覆盖度小结

- **83 条 HTTP 接口全部有真实 Controller 方法**，无占位/空方法（空壳类本身已被排除在计数之外）
- 其中 **5 条不是前端主动调用**，而是平台→服务端回调或本地模拟工具：
  `POST /api/front/pay/notify`、`POST /api/front/order/refund/notify`，以及 `/api/front/pay/mock/*` 3 条
- **前端可主动调用的接口 = 78 条**（83 − 2 条回调 − 3 条 mock）
- **mock 的 3 条接口具有条件性**：`MockPayController` 标注 `@ConditionalOnProperty(prefix="pay", name="mode", havingValue="mock", matchIfMissing=true)`，
  当前 `application.yaml:122` 为 `pay.mode: mock` 故**全部生效**；一旦切到 `wechat` 模式，这 3 条路由**从容器中消失**（不是返回 404 处理，而是根本不注册）
- **无鉴权接口 17 条**，明细见附录 C
- **权限码 29 个**，但**没有任何接口可以维护权限码本身**（`SysPermissionController` 原为空壳，已于 2026-11-11 删除），授权只能直接写库
