# 美年大健康体检管理系统 · 架构与设计图集

> 本目录是这个项目的**架构可视化资料**：把 196 个 Java 文件、83 条 REST 接口、17 张 MySQL 表、2 个 MongoDB 集合和 10 个 Redis 键前缀，压缩成一组可以一页页看懂的图。
>
> 所有图都用 **d2** 绘制，源码（`.d2`）与导出图（`.svg`）都在，改一行重画即可。

---

## 目录结构

```
docs-architecture/
├── README.md                  ← 本文件，图集索引与阅读顺序
├── architecture-notes.md      ← 图的逐张解读 + 设计取舍 + 已知缺口
├── api-inventory.md           ← 83 条接口全量清单（按端/模块分组的详细表格）
├── images/                    ← 导出的 SVG（矢量，可无损放大，Obsidian 可直接嵌入）
├── render.sh                  ← 一键重画全部图（自动带中文字体）
└── src/                       ← d2 源码，改图改这里
    ├── 01-系统分层架构.d2
    ├── 02-部署拓扑.d2
    ├── 03-项目思维导图.d2
    ├── 04a~04e-时序-*.d2
    ├── 05a~05d-ER-*.d2
    └── 06-接口全景.d2
```

---

## 一、先看这两张：整体印象

### 1. 系统分层架构

![系统分层架构](images/01-系统分层架构.svg)

**看什么**：从上到下 8 层——接入层 → 横切关注点 → Controller → Service → 数据访问 → 存储 → 外部云 → 异步调度（垂直流向，回边已去掉以免画布被撑宽）。
**一句话**：三套 API 面（front / mis / app）共用一个 Spring Boot 进程，靠 Service 层复用业务能力，存储层是 MySQL + Redis + MongoDB + MinIO 四件套。

- 源文件：[`01-系统分层架构.d2`](src/01-系统分层架构.d2) ｜ 矢量版：[`SVG`](images/01-系统分层架构.svg)

### 2. 部署拓扑

![部署拓扑](images/02-部署拓扑.svg)

**看什么**：应用**直跑在宿主机**（非容器），其余中间件全部是 Docker 容器 `restart=always`。
**重点**：MySQL 不是单实例，是 **7 个实例**（2 组一主两从 + 1 个 MGR 仲裁），应用经 `shardingsphere-proxy:3320` 访问，读写分离规则存在 ZooKeeper 里而非本地 yaml。

> ⚠️ 图中红框那条是真实事故留下的红线：**禁止在 4 个从库上手工建库建表**，会导致复制线程停摆且不自愈。详见 `docker_config/17-2026-11-07-mysql_a_s2复制中断（Error 1007 库已存在）.md`。

- 源文件：[`02-部署拓扑.d2`](src/02-部署拓扑.d2) ｜ 矢量版：[`SVG`](images/02-部署拓扑.svg)

---

## 二、再横向看：项目全貌

### 3. 项目思维导图

![项目思维导图](images/03-项目思维导图.svg)

**看什么**：五个主干——业务端 27 条 / 管理端 55 条 / App 端 1 条 / 技术架构 / 关键机制。
每个二级节点是一张卡片，卡片里写着该模块的**接口数 + 核心能力**，比只看目录更能看出"这个模块到底做了什么"。

- 源文件：[`03-项目思维导图.d2`](src/03-项目思维导图.d2) ｜ 矢量版：[`SVG`](images/03-项目思维导图.svg)

### 4. 接口全景

![接口全景](images/06-接口全景.svg)

**看什么**：83 条 REST 接口按端和模块摊开，每条带 HTTP 方法、路径、一句话用途、权限码。
**用途**：对着这张图能快速判断"某个功能有没有接口"，比翻 460 行的清单表快。

- 源文件：[`06-接口全景.d2`](src/06-接口全景.d2) ｜ 矢量版：[`SVG`](images/06-接口全景.svg)
- 详细契约（请求字段、校验规则、错误码）：[`api-inventory.md`](api-inventory.md)

---

## 三、按业务链路看：5 张时序图

拆成 5 张而不是一张，是因为塞在一张里会变成 1:3.4 的细长条，字小到看不清。

| # | 场景 | 关键机制 | 图 |
|---|---|---|---|
| 4a | **下单支付全链路** | QLExpress 计价 → 微信 Native 下单 → 回调验签解密 → SQL 守卫改单 | [SVG](images/04a-时序-下单支付.svg) |
| 4b | **体检预约** | 订单互斥锁 + Lua 原子扣号源 + 失败回滚 Redis | [SVG](images/04b-时序-体检预约.svg) |
| 4c | **体检签到** | 人脸活体检测 + 1:1 比对 + MinIO 存照 + MongoDB 建结果单 | [SVG](images/04c-时序-体检签到.svg) |
| 4d | **科室调流** | 每 20 秒定时刷推荐缓存（权重/优先级两种算法） | [SVG](images/04d-时序-调流.svg) |
| 4e | **体检报告生成** | 定时扫描 → 异步 POI 渲染 → MinIO → 回写状态 | [SVG](images/04e-时序-报告.svg) |

> 这 5 条链路的源码位置、边界条件、为什么这么设计，写在 [`architecture-notes.md`](architecture-notes.md) 里。

---

## 四、按数据看：4 张 ER 图

17 张表 + 2 个集合放一张图会宽到 14000px，所以按业务域拆成 4 张：

| # | 域 | 内容 | 图 |
|---|---|---|---|
| 5a | **系统管理 RBAC** | 7 表：用户/角色/部门/权限/资源模块/操作类型/配置 ｜ 含"无中间表，靠 JSON 数组关联"的坑 | [SVG](images/05a-ER-系统管理.svg) |
| 5b | **体检业务主数据** | 套餐 4 类体检项 + 促销规则 + MongoDB 快照锁价机制 | [SVG](images/05b-ER-体检业务.svg) |
| 5c | **客户与交易** | 客户/IM/定位 + 订单 + 支付回调日志 ｜ 含 order_status 状态机 | [SVG](images/05c-ER-客户与交易.svg) |
| 5d | **体检执行** | 预约/限额/调流/报告 + MongoDB 体检结果 ｜ 含 Lua 扣号与调流算法 | [SVG](images/05d-ER-体检执行.svg) |

---

## 推荐阅读顺序

```
1. 先看 01 分层架构        → 建立"有哪些层、各层放什么"的骨架
2. 再看 03 思维导图        → 知道业务上分几大块、每块多少接口
3. 按需查 06 接口全景      → 找具体接口
4. 深入业务时看 04 时序图   → 理解并发控制与外部交互
5. 改表/加字段前看 05 ER    → 看清关联关系与历史包袱
6. 部署/排障时看 02 拓扑    → 端口、容器、集群结构
```

---

## 怎么改这些图

图都是 d2 源码，改完用附带的脚本一键重画：

```bash
cd docs-architecture

./render.sh              # 全部 13 张重画
./render.sh 01 04b       # 只重画前缀为 01、04b 的图
D2_CJK_FONT=/path/to/your.ttf ./render.sh   # 换字体
```

脚本会自动处理中文字体，**这一步不能省**：d2 默认的 Source Sans Pro 没有中文字形，每个汉字都会触发系统字体查找并累积嵌入字节，图一大就报：

```
err: failed to compile ...: scene: retained font bytes exceed limit 67108864
```

手工单张渲染的等价命令：

```bash
d2 --font-regular /home/sky/.local/share/fonts/win-fonts/simhei.ttf \
   --font-bold    /home/sky/.local/share/fonts/win-fonts/simhei.ttf \
   --font-semibold /home/sky/.local/share/fonts/win-fonts/simhei.ttf \
   --font-italic  /home/sky/.local/share/fonts/win-fonts/simhei.ttf \
   --font-mono    /home/sky/.local/share/fonts/win-fonts/simhei.ttf \
   --pad=30 src/01-系统分层架构.d2 images/01-系统分层架构.svg
```

> 字体选 `simhei.ttf` 而不是 `Deng.ttf`：等线在「跨嵌套容器且带标签的连线」上会算出 0 高度 label 直接编译失败（`labelDimensions has invalid value xx0`），simhei 实测正常。

四个已踩过的 d2 坑（都验证过，别重犯）：

| 坑 | 现象 | 正确写法 |
|---|---|---|
| 注释用 `//` | 不报错，但 `//` 被当成节点名，生成空节点把布局撑歪 | 用 `#` |
| 多行文本用真实换行 | 报 `double quoted strings must be terminated` | 写成 `\n` 转义 |
| 跨嵌套容器连线写子节点 | 报 `labelDimensions has invalid value xx0`，或生成占位节点 | 连**容器**，或用全限定路径 |
| 回边（`L4 -> L8` 这类） | 不报错，但画布被撑宽、中间大片留白 | 改成单向 DAG 或去掉回边 |

## 已知缺口（图上如实标注，未美化）

这些是本次梳理时从源码里核出来的，图上都标了 ⚠：

1. ~~8 个空壳 Controller 无任何路由~~ → **已于 2026-11-11 清理完毕**。删除了 8 个空壳 Controller、7 对空 Service 接口/Impl、6 个孤儿 Mapper（含 XML）、5 个孤儿 entity、2 个死代码 Form，共 42 个文件（接口数仍为 83，业务无损失）。详见[清理记录](#空壳代码清理记录2026-11-11)。
2. **29 个权限码没有维护接口** —— 只能直接写库授权。
3. **17 条接口无任何鉴权注解** —— 含 3 条支付/退款回调（合理）、3 条 mock 支付、mis 登录（合理），但也有 `GET /api/front/pay/result`（知道单号就能查任意订单）、`GET /api/mis/dept`、`GET /api/mis/role` 这类可未登录拉取的。
4. **体检“已完成”状态无 HTTP 入口** —— `order_status=6` 只有定义没有写入点（原死代码 `FinishExamForm` 已于 2026-11-11 清理，功能仍缺失）。
5. **Knife4j 未分组 `app.controller`** —— doc.html 看不到 App 端那 1 条接口，容易误判成“App 端没接口”。

详细证据与行号见 [`architecture-notes.md`](architecture-notes.md) 与 [`api-inventory.md`](api-inventory.md)。

---

## 空壳代码清理记录（2026-11-11）

清理前源码里有 42 个「零接口、零引用」的空壳文件，已全部删除。**接口数清理前后都是 83 条，业务功能零损失**，`mvn clean package` 通过（194 个主源文件）。

### 删了什么

| 类别 | 数量 | 判据 | 例子 |
|---|---|---|---|
| 空壳 Controller | 8 | 5 行、零路由注解、零 import | `SysConfigController`（类体全空） |
| 空 Service 接口 | 7 | 接口体为空，无任何方法声明 | `MedDepartmentFlowService` |
| 空 Service 实现 | 7 | 实现空接口，类体为空 | `MedDepartmentFlowServiceImpl` |
| 孤儿 Mapper 接口 | 6 | 无人注入 | `SysPermissionMapper` |
| 孤儿 Mapper XML | 6 | namespace 指向已删除的 Mapper | `SysPermissionMapper.xml` |
| 孤儿 entity | 5 | 唯一引用者是已删的 Mapper | `RecoverYourDataInfoEntity` |
| 死代码 Form | 2 | 无任何 Controller 引用 | `FinishExamForm`、`GetPaymentResultForm` |

### 保留了什么（看似空壳、实则在用）

| 文件 | 为什么不能删 |
|---|---|
| `SysConfigService` / `SysConfigServiceImpl` | **不是空壳**——有 2 个真实方法（`getFlowRegulationMode`、`setConfigValue`），被 `FlowRegulationController` 实际调用，删了编译直接失败 |
| `CheckupServiceImpl` | 正常在用，只是顺带移除了它对空 `CheckupMapper` 的注入 |
| `XSSFilter` | 通过 `@WebFilter(urlPatterns="/*")` 注册，零代码引用但由 Servlet 容器扫描生效 |
| `MedDepartmentFlowEntity`、`SysDepartmentEntity`、`CrmCustomerImEntity` 等 | 仍被在用的 Mapper 引用 |

### 没有改动的东西

- **数据库表一张没删**：17 张 MySQL 表、2 个 MongoDB 集合、全部数据都在。删的只是 Java 里没人引用的 entity 类。
- **业务代码零改动**：除了 `CheckupServiceImpl` 移除一行注入字段 + 一行 import，其余 40 个文件是纯删除。
- **恢复方式**：备份在 `/tmp/mnd-stub-backup-20261111-191155`（42 个文件，保留原目录结构），或 `git checkout HEAD -- <path>`。

### 验证命令与输出

```bash
export JAVA_HOME=/home/sky/.local/share/mise/installs/java/21.0.12+101.0.LTS
mvn -o -DskipTests clean package
```

```
[INFO] Compiling 194 source files with javac [debug parameters release 21] to target/classes
[INFO] Building jar: .../target/mnd-health-hub-0.0.1-SNAPSHOT.jar
[INFO] BUILD SUCCESS
```

孤儿检测脚本输出：`剩余孤儿: 无 ✓`　｜　接口数复核：`83`（清理前后一致）

> ⚠️ 注意：`mvn` 的退出码在管道里会被 `tail`/`grep` 吞掉，必须看 `PIPESTATUS` 或直接看 `BUILD SUCCESS`。另外本机 shell 默认 JDK 是 17，**必须显式 `export JAVA_HOME=...21...`**，否则报「不支持发行版本 21」而退出码仍可能是 0。

---

## 统计口径

| 项目 | 数值 | 来源 |
|---|---|---|
| Java 源文件 | 196 个 / 14,579 行（清理前 233 个 / 14,926 行） | `find src -name "*.java" \| xargs wc -l` |
| REST 接口 | **83 条**（front 27 / mis 55 / app 1） | 逐 Controller 静态扫描，双向 diff 校验 |
| WebSocket 端点 | 1 个 | `socket/MessagePushEndpoint.java` |
| MySQL 表 | 17 张（表全部保留，仅删了 5 个无人引用的 entity） | `@TableName` 注解 + 附录 D 表结构 |
| MongoDB 集合 | 2 个（`goods_snapshot`、`checkup_result`） | `@Document` 注解 |
| Redis 键前缀 | 10 类 | `common/constant/RedisKeyConstant.java` |
| 权限码 | 29 个业务码 + `ROOT` | `@SaCheckPermission` 全量抽取 |

> 生成时间：2026-11-11　｜　对应提交：`6e52658 "全部接口完成"`（分支 `dev`）
