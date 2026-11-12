# Projects

两个 Java 后端项目的源码合集：一个**体检套餐售卖与履约系统**（后端 + 前端），一个**微服务电商**练习项目见隔壁仓库 [hmall](https://github.com/zoujinfu/hmall)。

> 个人学习 / 实战项目，不是生产系统。仓库里不含任何真实商户号、云厂商密钥或生产数据。

---

## 目录

```
Projects/
├── mnd-health-hub/        体检系统后端（Spring Boot 3.5.6）
│   ├── src/               Java 源码 + Mapper XML
│   ├── sql/               建表脚本与测试数据生成脚本
│   └── docs-architecture/ 架构图、接口清单、设计取舍（d2 源码 + SVG）
└── mnd-health-vue/        体检系统前端（Vue 3 + TypeScript + Vite）
```

## 一、mnd-health-hub：体检套餐售卖与履约系统

串起「购买 → 预约 → 核验 → 录入 → 出报告 → 邮寄」整条业务链：客户在小程序/网页下单买体检套餐，到店签到核验，医生录入结果，系统生成报告并邮寄。

**技术栈**：Spring Boot 3.5.6、MyBatis、MySQL 8.0（MGR 集群 + ShardingSphere-Proxy 读写分离）、Redis 7、MongoDB、MinIO、RabbitMQ、Sa-Token

**几个值得看的设计**

| 问题 | 做法 | 代码位置 |
|---|---|---|
| 预约名额超卖 | 「校验余量 + 扣减名额」封装成 Lua 脚本单次 EVAL 原子执行，回滚脚本用 `actualCount <= 0` 兜底防扣成负数 | `service/Impl/AppointmentServiceImpl` |
| 员工端 / 客户端两套登录态 | Sa-Token 双 `StpLogic` 隔离，`@SaCheckPermission` 落到方法级 | `config/satoken/` |
| 读写分离下「刚提交就读不到」 | 自定义 MyBatis 拦截器给分页 SQL 注入 ShardingSphere 强制路由 Hint | `config/` |
| 报告集中生成阻塞前台 | 凌晨按批投递 RabbitMQ，消费端渲染 Word 传 MinIO，失败进死信 | `job/`、`mq/` |
| 支付联调 | `PayGateway` 抽象隔离真实微信支付与本地 Mock，Mock 侧复刻 v3 的 RSA 验签 + AES-GCM 解密 | `pay/` |

**数据库**：17 张表；用 7 实例 MySQL MGR（2 主 4 从 + 1 只读节点）演练过复制中断、redo 损坏的恢复，过程写在 `docs-architecture/architecture-notes.md`。

## 二、mnd-health-vue：配套前端

Vue 3.5 + TypeScript + Vite + Element Plus，分「客户端」与「管理端（mis）」两套界面，接口默认指向 `http://127.0.0.1:8080/api`。

---

## 本地运行

需要 JDK 21、Maven 3.10、MySQL 8（默认连 ShardingSphere-Proxy `127.0.0.1:3320`）、Redis、MongoDB、MinIO、RabbitMQ。

**敏感配置全部走环境变量**，仓库里不留口令：

| 环境变量 | 用途 |
|---|---|
| `DB_PASSWORD` | MySQL / Proxy 口令 |
| `REDIS_PASSWORD` | Redis 口令 |
| `MONGO_URI` | MongoDB 连接串（默认 `mongodb://127.0.0.1:27017/mnd-health`） |
| `MINIO_ACCESS_KEY` / `MINIO_SECRET_KEY` | MinIO 账号 |
| `KEYSTORE_PASSWORD` | `src/main/resources/keystore.p12` 的密码（本地自签证书，仅用于 HTTPS 调试） |
| `TENCENT_CLOUD_SECRET_ID` / `_SECRET_KEY` | 腾讯云人脸识别（不配则签到接口不可用） |
| `WECHAT_PAY_MCH_ID` 等 4 项 | 真实微信支付参数（默认 mock 模式用不到） |

也可以写进 `mnd-health-hub/config/application-local.yaml`（该目录已在 `.gitignore` 里，`application.yaml` 用 `optional:` 方式导入，不存在也能启动）：

```yaml
spring:
  datasource:
    password: 你的库口令
  data:
    redis:
      password: 你的 Redis 口令
```

**支付默认 `pay.mode: mock`**：不需要商户号就能跑通下单 → 支付 → 回调整条链路，回调报文用本地生成的密钥模拟微信 v3 的签名与 AES-GCM 加密。

---

## 文档

`mnd-health-hub/docs-architecture/` 是这个项目最有价值的部分：

- `README.md` — 架构图集索引（系统分层、部署拓扑、时序、ER、接口全景，共 15 张，d2 源码可直接改）
- `api-inventory.md` — 80+ 条 REST 接口清单，标注实现状态与外部依赖
- `architecture-notes.md` — 每张图的解读、设计取舍、踩过的坑和已知缺口

---

## 说明

- 代码为个人学习与实战练习，业务参照连锁体检机构的公开流程建模，不是任何公司的生产系统。
- 测试数据由脚本生成（`sql/test_data/`），姓名、手机号、身份证号均为虚构。
- 欢迎提 Issue 交流，但请别把这里的配置当成生产模板。
