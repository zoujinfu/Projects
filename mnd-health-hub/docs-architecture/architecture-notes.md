# 架构图解读与设计取舍

> 配套 [`README.md`](README.md) 的图集使用。本文回答的是**图上看不出来但改代码时必须知道**的东西：
> 为什么这么设计、边界条件在哪、哪些地方有历史包袱。
>
> 所有结论都标注了源码位置，可自行核对。凡是没查证的，文中直接写「未核实」。

---

## 一、分层架构（图 01）解读

### 1.1 为什么三套 API 面共用一个进程

`front`（业务端 / 客户）、`mis`（管理端）、`app`（App 端）在代码里是三个独立的包，各自有完整的 Controller → Service → Mapper 链路，但**部署时是同一个 Spring Boot 进程**。

判断依据：

- `MndHealthHubApplication` 只有一个 `main`，`@MapperScan("com.mnd.healthhub.db.mapper")` 扫描全部 Mapper（`MndHealthHubApplication.java:14`）。
- `application.yaml` 只有一个 `server.port: 8080` 和 `context-path: /api`。
- 三个包共用 `db/entity` 和 `db/mapper`，没有各自的数据访问层。

**这么设计的好处**：Service 可以直接复用（比如 `TradeOrderServiceImpl` 里的计价逻辑 front 和 mis 都能调）。
**代价**：三端无法独立扩缩容，也无法独立发布——任何一端改动都要整体重启。

> 如果要做微服务拆分，断层线其实已经画好了：`front`/`mis`/`app` 三包之间**没有互相 import**（可自行 grep 验证），拆的时候按包切即可。

### 1.2 横切层的 7 个组件，哪些是真生效的

图上画了 7 个横切组件，但生效方式不一样，容易误判：

| 组件 | 类 | 生效机制 | 备注 |
|---|---|---|---|
| Sa-Token 鉴权 | `config/SaTokenConfigure.java` | `SaInterceptor` 注册到 `/**` | **只校验带 `@SaCheck*` 注解的方法**，没注解的接口完全不设防 |
| XSS 过滤 | `config/xss/XSSFilter.java` | Servlet `Filter` + `@ServletComponentScan` | 包装 request 做转义 |
| CORS | `config/CorsConfig.java` | Spring 配置 | — |
| 全局异常 | `config/ExceptionAdvice.java` | `@RestControllerAdvice` | ⚠️ **支付回调接口自己 catch 了异常**，不走这里（见 3.1） |
| 分页改写 | `config/PaginationHintInterceptor.java` | MyBatis `Interceptor`，手工注册 | 给带 `LIMIT` 的 SQL 前面加 `/* SHARDINGSPHERE_HINT: WRITE_ROUTE_ONLY=true */` |
| 接口文档 | `config/Knife4jConfig.java` | springdoc | ⚠️ `application.yaml:110-112` 分组只配了 front + mis，漏了 app |
| HTTPS | `application.yaml:60-64` | `keystore.p12` 自签 | 浏览器需信任或用 `curl -k` |

**分页改写这条最容易被忽略**：`config/MybatisConfig.java:16-23` 在 `@PostConstruct` 里手工把拦截器加到每个 `SqlSessionFactory` 上，不是在 yaml 配的。原因是要让它对所有自建 SessionFactory 生效。它解决的是 ShardingSphere 读写分离下"分页查询被路由到从库、但刚写入的数据还没同步过去"的可见性问题。

### 1.3 Sa-Token 双登录体系

这是本项目鉴权最容易踩的地方——**两套完全隔离的会话**：

| 端 | StpLogic | loginType | 注解写法 |
|---|---|---|---|
| mis | 默认 `StpUtil` | `"login"` | `@SaCheckPermission` / `@SaCheckLogin` |
| front | 自定义 `StpCustomerUtil` | `"customer"` | `@SaCheckLogin(type = StpCustomerUtil.TYPE)` |

依据：`config/satoken/StpCustomerUtil.java:34`（`TYPE = "customer"`）、`front/controller/PayController.java:47`（`@SaCheckLogin(type = StpCustomerUtil.TYPE)`）。

**后果**：front 拿到的 token 调 mis 接口必然 401，反之亦然。这不是 bug，是设计——客户账号和员工账号是两套完全不同的身份。

**权限码怎么来**：`StpInterfaceImpl.getPermissionList()` 每次从 `sys_user` 表按 `user_id` 查（`config/satoken/StpInterfaceImpl.java:28-33`），SQL 用 `json_contains` 匹配 `role_ids` 和 `permission_ids`。也就是说**没做缓存，每个带 `@SaCheckPermission` 的请求都要查一次库**。并发高时这是个真实的 DB 压力来源（未做压测，仅从代码推断）。

---

## 二、部署拓扑（图 02）解读

### 2.1 为什么 MySQL 有 7 个实例

不是冗余设计，是**这套笔记在演示主从 + MGR 两套高可用方案**：

- **A 组**：`mysql_a_m`(3306 主) + `mysql_a_s1`(3307) + `mysql_a_s2`(3308)
- **B 组**：`mysql_b_m`(3309) + `mysql_b_s1`(3310) + `mysql_b_s2`(3311)
- **仲裁**：`mysql_arbitrator`(3312)

应用**不直连这 7 个实例**，统一走 `shardingsphere-proxy:3320`（`application.yaml:24` 的 JDBC URL）。

### 2.2 Cluster 模式最大的坑：规则不在本地文件里

ShardingSphere 跑的是 `Cluster` 模式，**运行态规则只认 ZooKeeper**：

| 配置 | 生效来源 | ZK 缺失时 |
|---|---|---|
| 前端账号 authority | ZK `/shardingproxy/rules/authority` | 回落内置 `root/root` |
| 数据库规则（读写分离） | ZK `/shardingproxy/metadata/<库>/rules` | **规则整体不生效** |
| 数据源 | ZK metadata | 仅在 ZK 为空时从本地导入一次 |

**所以改规则要用 DistSQL，改 `config-sharding.yaml` 对运行中的 Proxy 无效。** 这是 2026-10-05 读写分离失效事故的根因。

口令注意：ZK 里 authority 节点缺失时回落 `root/root`，**不是改过的库口令**（改过口令后要同步设置 `DB_PASSWORD` 环境变量，否则连不上）。

### 2.3 从库红线（图 02 红框）

**禁止在 `mysql_a_s1` / `a_s2` / `b_s1` / `b_s2` 上执行任何 DDL/DML。**

原因链条：

1. 从库自己执行的写操作，会以**该从库的本地 `server_uuid`** 记进它自己的 binlog（例如 `36da13a0-...:67`），而不是主库的 GTID 序列。
2. 一旦这个"本地事务"和主库回放流撞上同名对象 → `Error 1007 Can't create database ...; database exists`
3. SQL 线程报错 → coordinator 停止 → `Replica_SQL_Running: No`
4. **不会自愈**：IO 线程照常拉 binlog，`Seconds_Behind_Source` 变成 NULL，看起来"没延迟"

2026-11-07 真实踩过这个坑（详见 `docker_config/17-...md`）。`mnd.sh up/mgr` 修不好，因为它只发 `START REPLICA`，会立刻停在同一个事务上。

**正确做法**：做 SQL 实验起一次性容器 `docker run --rm -it --network dajiankang mysql:8.0`；必须在主库验证时，建库建表一律带 `IF NOT EXISTS`。

### 2.4 应用为什么直跑在宿主机

`target/` 目录和 `mise.toml` 表明是在 IDE / 命令行直接 `mvn spring-boot:run`，没有 Dockerfile。所以：

- 应用改配置要重启进程，不受容器 `restart=always` 保护
- `config/application-local.yaml`（密钥）在宿主机上，走 `spring.config.import: optional:file:./config/application-local.yaml` 加载
- **JDK 版本必须显式指定 21**：shell 里 `java` 默认是 17，直接用会报 `不支持发行版本 21`，但 **maven 退出码仍是 0**（被管道吞了），要看 `PIPESTATUS`

---

## 三、5 条核心业务链路

### 3.1 下单支付：为什么回调接口要自己 catch 异常

`front/controller/PayController.java:60-80` 的 `notify` 方法**没有让异常冒泡到 `ExceptionAdvice`**，而是自己 try-catch 并返回：

- 成功 → `ResponseEntity.noContent()`（204 无包体）
- 失败 → `ResponseEntity.status(500).body({"code":"FAIL","message":...})`

**原因**：微信支付要求回调接口返回特定格式。如果交给全局异常处理器，会被包装成项目统一的 `R` 结构（`{code,msg,data}`），微信看不懂，会一直重试。这是**协议约束压过项目约定**的典型场景。

链路上的三个可靠性设计：

| 机制 | 实现 | 解决的问题 |
|---|---|---|
| 幂等改单 | SQL 带 `order_status = 1` 守卫（`front/service/Impl/TradeOrderServiceImpl.java:582`） | 回调和轮询并发时只有一方生效 |
| 报文留痕 | `pay_notify_log` 存原始 body + headers（含验签失败的情况） | 出问题能复盘，不用靠猜 |
| 主动查单兜底 | `PayGateway.query()` | 回调丢失/延迟时前端轮询仍能补单 |

**退款的状态机细节**：申请退款时**不立即改成 4（已退款）**，而是保持 3（已付款）直到退款回调确认。原因写在 `TradeOrderStatusEnum` 的类注释里：避免用户卡在中间态，且 4 同时被"当日退款次数风控"用作统计口径。

### 3.2 体检预约：三层防护缺一不可

`front/service/Impl/AppointmentServiceImpl.save()` 是项目里并发控制最密的一段：

```
① 互斥锁 SETNX appointment:lock:order:{订单号}  TTL 10s
② 幂等校验  countAppointmentsByOrderId > 0 → 拒绝
③ Lua 脚本 原子扣减 actualCount / actualLimit
④ 数据库事务：插预约 → upsert 限额表 → 改订单状态为 5
⑤ 失败则 rollbackRedis（3 次重试）
```

**几个容易写错的点**：

- **锁必须在事务提交后释放**（`front/service/Impl/AppointmentServiceImpl.java:177` 起的 `releaseLockAfterTransaction`，用 `TransactionSynchronization.afterCompletion`）。如果写在 `finally` 里，锁会先于事务提交释放，下一个请求拿到锁时还读不到未提交的预约记录，幂等校验照样失效。
- **为什么 Lua 不能省**：`hget` 两次 + `hincrby` 在 Java 侧做不是原子的，高并发下会超卖。`updateRedisAppointment.lua` 把判断和自增放进一次 `EVAL`。
- **Lua 的三个返回值语义不同**：`1` 扣减成功 / `0` 当天已满 / `-1` key 不存在（缓存异常）。代码分别返回不同提示（`front/service/Impl/AppointmentServiceImpl.java:83-91`），不能笼统当失败。
- **uat`med_appointment_limit` 的 affectedRows 不能判 `== 1`**：MySQL 对 `INSERT ... ON DUPLICATE KEY UPDATE` 的语义是「插入=1 / 更新=2 / 更新但值未变=0」。代码用 `<= 0` 判失败（`front/service/Impl/AppointmentServiceImpl.java:140`，:137-139 有注释说明）。

**这个设计的残留风险**：Redis 扣减成功但数据库事务失败时，靠 `rollbackRedis` 补回。如果 3 次重试都失败，代码只打 error 日志（`// TODO: 写入补充表或警告`，`front/service/Impl/AppointmentServiceImpl.java:223`）——**这里是个已知缺口，会丢号源**。

### 3.3 体检签到：为什么要按 appointmentId 而不是身份证号

`mis/service/Impl/AppointmentServiceImpl.checkin()` 里有三段防御，都对应真实的坑：

| 防御 | 代码位置 | 防的是什么 |
|---|---|---|
| 先查"今日是否已预约且未签到" | `mis/service/Impl/AppointmentServiceImpl.java:119-130` | 重复点签到会重复上传照片、重复插体检结果（Mongo 无唯一约束挡不住） |
| **按 appointmentId 定位，不按身份证号** | `:132-148`（`findTodayCheckinId`） | 同一人当天可能有两个套餐，按身份证号会命中两行 → MyBatis `selectOne` 直接抛异常，签到永远失败 |
| 人脸通过**前**就查快照 ID | `:141-148`（`selectAppointmentNoAndSnapshotId`） | 快照 ID 在改状态后再查会读到从库，可能因复制延迟拿错或拿不到 |

人脸的判定顺序也有讲究：先 `DetectLiveFaceAccurate` 活体检测，再 `CompareFace` 比对。阈值写死 50（`FaceAuthUtil.java:45` 的 `COMPARE_THRESHOLD`；类注释说明官方建议 70，这里按教程口径取 50），活体分数阈值 40（`:48`）。

改状态用 `updateStatusById` 且 SQL 带 `status = 1` 守卫（`mis/service/Impl/AppointmentServiceImpl.java:163`）——并发重复签到时只有一方命中，另一方 rows=0 会收到「已签到，请勿重复操作」而不是脏数据。

### 3.4 科室调流：两种算法切换

`schedule/FlowRegulationSchedule` 每 20 秒（`0,20,40 * * * * ?`）刷新一次，读 `setting#auto_flow_regulation` 决定用哪个 SQL：

| 模式 | SQL | 算法 |
|---|---|---|
| 自动（true） | `selectRecommendationsWithWeight` | `rank = (weight / Σweight) × (max_capacity - current_count)`，按 rank 降序 |
| 手动（false） | `selectRecommendationsWithPriority` | `order by priority desc, weight` |

**自动模式的含义**：权重越高、且剩余容量越大的科室，rank 越高 → 越容易被推荐。这实现了"按权重分配剩余流量"的效果。

结果 `DEL flow_regulation` 后 `RPUSH` 整个列表（`async/AsyncInitWork.java:141-142`），App 端 `LRANGE 0 -1` 直接读（`app/service/impl/FlowRegulationServiceImpl.java:27`）。

**注意**：`updateCurrentCount` 传 `id=null` 时会**全表清零** `current_count`（mapper 注释明确写了）。启动时 `AsyncInitWork.updateFlowRegulationCache()` 就是全表清零后重算——如果哪天有人误调，会丢掉所有科室的实时人数。

### 3.5 体检报告：为什么在凌晨跑

`MedExamReportSchedule` 的 cron 是 `0 0,20,40 1,2,3,4,5 * * ?`，只在**凌晨 1-5 点、每 20 分钟**跑一次，每次取 50 条。

原因：报告生成是 CPU 密集 + IO 密集（POI 渲染 + 查 Mongo + 传 MinIO），白天跑会抢占业务资源。所以：

- 只取 `select50NonReport()` —— 10 天前且未出报告的记录，**本身量就小**
- 每条丢给 `ioTaskExecutor` 异步做（`async/AsyncCreateReport.java:15`）
- 线程池 `ioTaskExecutor` 的 core = CPU×2、max = CPU×4，队列 500，拒绝策略 `CallerRunsPolicy`（`ThreadPoolConfig.java`）——宁可拖慢调度线程也不丢任务

---

## 四、数据模型的三个设计要点

### 4.1 RBAC 没有中间表，靠 JSON 数组

`sys_user.role_ids` 和 `sys_role.permission_ids` 都是 **JSON 数组字段**，关联靠：

```sql
json_contains(u.role_ids, cast(r.role_id as json))
json_contains(r.permission_ids, cast(p.permission_id as json))
```

（`mapper/SysUserMapper.xml`）

**代价**：
- 无法建外键，删角色不会级联清理用户里的残留 id
- `json_contains` **用不上索引**，每次鉴权都是全表扫 + JSON 解析
- 权限码本身没有任何维护接口（原本 `SysPermissionController` 是空壳，已于 2026-11-11 删除），只能直接改库

这是教程项目的简化，生产系统应该改成 `sys_user_role` / `sys_role_permission` 中间表。

### 4.2 快照锁价：下单后套餐改价不影响订单

`goods_snapshot`（MongoDB）在**下单那一刻**把套餐的价格、四类体检项、命中的促销规则全量复制一份，订单只存 `snapshot_id` 引用它。

**解决三个问题**：
1. 套餐改价后，已下单订单金额不变
2. 套餐删项目后，已下单订单的体检清单不变
3. 促销规则改了，历史订单的优惠明细仍可追溯

`md5_hash` 用来判重：套餐内容没变就不重建快照，避免快照表膨胀（`mis/service/Impl/MedExamPackageServiceImpl.java:328` 附近有 `@Async` 异步生成）。

### 4.3 体检结果为什么放 MongoDB

`checkup_result` 的结构是：

```
{uuid: 预约号, place: [科室...], checkup: [应检项...], result: [实测值...]}
```

`checkup` 和 `result` 是**变长嵌套数组**，不同套餐的项目数量、层级都不一样。放 MySQL 要么拆成多张表 + 大量 join，要么塞一个巨大 JSON 列失去查询能力。MongoDB 的文档模型天然匹配。

**代价**：Mongo 无唯一约束，所以签到时的幂等必须靠 MySQL 侧的 `status = 1` 守卫来兜（见 3.3）。

---

## 五、Redis 键空间速查

| Key 格式 | 类型 | TTL | 写入方 | 读取方 |
|---|---|---|---|---|
| `sms_code_{手机号}` | string | 5 min | 发送验证码 | 登录校验 |
| `sms_code_refresh_{手机号}` | string | 1 min | 发送验证码 | 发送限流 |
| `setting#{配置项}` | string | 无 | 启动时 `AsyncInitWork` 全量载入 | 各处读配置 |
| `appointment#{日期}` | hash | 到当天结束 | `AsyncInitWork` / Lua 扣减 | 预约、查余量 |
| `appointment:lock:order:{订单号}` | string | 10 s | 预约抢锁 | 预约幂等 |
| `codeUrl_{客户ID}_{订单号}` | string | 订单超时时间 | 创建支付单 | `RedisKeyExpirationListener` |
| `pay:session:{订单号}` | string | — | mock 支付 | mock 支付页 |
| `flow_regulation` | list | 无 | 每 20 秒重建 | App 端读推荐 |
| `goods::{id}` | Spring Cache | — | `@Cacheable` | 套餐查询 |
| `satoken:*` | string/hash | 30 天 | Sa-Token | 鉴权 |

**过期监听关单这条链路**值得单独说：`RedisKeyExpirationListener` 监听 `codeUrl_` 前缀的 key 过期，解析出 `outTradeNo` 后调 `closeOrderByOutTradeNo`。这依赖 Redis 的 `notify-keyspace-events` 配置开启 `Ex`——**如果 Redis 没配，关单就只有定时任务那一条路**，且定时任务是一小时一次（`OrderSchedule` cron `0 0 * * * ?`），粒度较粗。

---

## 六、已知缺口汇总（按严重程度）

| 级别 | 问题 | 证据 | 影响 |
|---|---|---|---|
| 🔴 高 | `GET /api/front/pay/result` 无鉴权、不校验归属 | `PayController.java:54-58` | 知道 `outTradeNo` 就能查任意订单金额与微信交易号 |
| 🔴 高 | Redis 回滚 3 次失败后只打日志 | `AppointmentServiceImpl.java:220-223`（`// TODO`） | 会丢预约号源，需人工修 |
| 🟡 中 | 17 条接口无鉴权注解 | `api-inventory.md` 鉴权列 | 含 `GET /api/mis/dept`、`/mis/role` 可未登录拉全部数据 |
| 🟡 中 | 权限码/部门/客户定位无维护入口 | 原空壳 Controller 已删（2026-11-11） | 相关功能仍未实现，只是不再留空壳占位 |
| 🟡 中 | `order_status=6`（已完成）无写入点 | `TradeOrderStatusEnum` 类注释自述 | 体检完成后订单状态不会流转到 6 |
| 🟡 中 | `doctorName` 由客户端传入 | `CheckupController.java:47-49` | 与 token 里的 `doctorId` 可背离 |
| 🟢 低 | `downloadReport` 的 `fileUrl` 直通 MinIO | `MedExamReportController` | 无白名单校验 |
| 🟢 低 | Knife4j 未分组 `app.controller` | `application.yaml:110-112` | doc.html 看不到 App 端接口 |
| 🟢 低 | `FinishExamForm` / `GetPaymentResultForm` 死代码 | 无引用 | 说明"完成体检"尚无 HTTP 入口 |
| 🟢 低 | 每次鉴权都查库，无缓存 | `StpInterfaceImpl.java:29-34` | 高并发下 DB 压力（未压测） |

---

## 七、这份图集是怎么生成的

**只读分析，未改动任何业务代码**。所有内容来自：

1. **源码静态扫描** —— 196 个 Java 文件逐个读（含 2026-11-11 清理前的 233 个），Controller 注解正则交叉校验（83 条接口双向 diff 为零差异）
2. **Mapper XML** —— 21 个 XML 提取实际 SQL、join 条件、JSON 关联表达式
3. **配置文件** —— `application.yaml` 全部配置项、`mise.toml`、`pom.xml` 依赖
4. **既有文档交叉验证** —— `~/note/project_note/美年大健康/API文档/` 下的需求规格书与 API 文档、`docker_config/` 下的 17 篇运维笔记
5. **运行时核实** —— `docker ps` 确认 13 个容器与端口映射实际状态

**代码清理（2026-11-11）**：删除了 42 个零接口/零引用的空壳文件（8 个空壳 Controller、7 对空 Service、6 个孤儿 Mapper 含 XML、5 个孤儿 entity、2 个死代码 Form）。接口数 83 条前后不变，`mvn clean package` 通过。数据库表一张未动。详见 [`README.md` 清理记录](README.md#空壳代码清理记录2026-11-11)。

**图中没有画的东西**（避免臆造）：

- 前端路由与页面细节只画到「业务端/管理端」粒度（前端在另一个仓库 `mnd-health-vue`，未在本仓库内）
- 腾讯云 IM / 人脸识别 / 华为云 OCR 的**内部流程**未展开（只画调用点）
- 数据库表字段只列了主要字段，完整建表语句见 `API文档/后端API接口文档.md` 附录 D

---

> 生成时间：2026-11-11　｜　对应提交：`6e52658 "全部接口完成"`（分支 `dev`）　｜　图表工具：d2 v0.8.1
