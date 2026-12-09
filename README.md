# drone-dispatch-server（服务端工程根目录）

> 本目录是四个平级独立 Git 仓库之一（仓库名即目录名 `drone-dispatch-server`），提交记录与服务端相关，
> 与 `drone-dispatch-prototype`、`drone-dispatch-web`、`drone-dispatch-h5` 三仓互不混杂。
> 四仓总览与 GitHub 地址见 [`drone-dispatch-prototype` 的 README](https://github.com/dnmsrc/drone-dispatch-prototype#项目全貌与仓库分布)。

本目录放置**所有服务端工程**（后端 API，以及将来可能的定时任务、支付回调网关等）。前端在另外两个独立仓：
[`drone-dispatch-web`](https://github.com/dnmsrc/drone-dispatch-web)（管理后台）与 [`drone-dispatch-h5`](https://github.com/dnmsrc/drone-dispatch-h5)（用户端 H5 / 小程序）。

## 当前状态

**技术栈**：Java 21（Microsoft OpenJDK）+ Maven 3.9.11 + Spring Boot 4.1.2 + MySQL 8.4.10。

已完成基础链路与最小骨架，并交付 **8 个业务域接口**：登录鉴权、场地（含场地档案）、档期、计价、支付、字典、用户（管理端用户列表）、H5 用户端登录。19 张表的 DDL 已落地本地库 `drone_dispatch`（完整建表脚本见 `db/schema.sql`，种子与迁移脚本同目录，演示用户见 `db/seed-users.sql`）。**场地档案**已从 4 个业务列扩到 27 个（23 个档案列：城市/空域/物理条件/容量/合规/备注），并新增 H5 匿名只读 `GET /api/h5/venues`；7 条云南演示档案见 `db/seed-venues.sql`，存量库迁移见 `db/alter-venue-profile.sql`（字段依据与与文档的差异见 `docs/场地档案字段与接口-交付说明.md`）。订单 / 合同 / 退款 / 咨询 / 媒体库的**表结构已建**（`orders`、`order_price_items`、`order_events`、`payments`、`refunds`、`reviews`、`order_media`、`contracts`、`contract_payment_schedule`、`company_bank_accounts`），但 Java 侧尚无对应的 controller/service/repository；H5 端目前只接了登录鉴权（`/api/h5`）、场地清单与**申请单草稿**（`PUT/GET/DELETE /api/h5/apply-draft`，登录态跨设备续填，表 `apply_draft`，存量库迁移见 `db/alter-apply-draft.sql`），下单等业务接口仍在 H5 前端 mock 里（内部路线图、ER 图与测试报告不随仓库公开）。

安全基线（2026-11 先行测试后整改）：仓库内置的 JWT 默认密钥仅限本地开发，`prod` / `production` profile 下仍用默认值会**拒绝启动**；令牌每个请求按 id 查库校验账号存在、启用状态与角色；登录失败按「账号 + IP」限流（默认 5 次 / 5 分钟，可在 `application-dev.yml` / `application-prod.yml` 的 `app.security` 下调整，`login-max-failures: 0` 关闭）。

## 本地运行

前置：JDK 21、Maven 3.9+、Docker Desktop（数据库跑在容器里）。

本机原 `D:\environment\mysql` 已移除，开发库统一由容器提供。需要改口令时在本目录建 `.env`（已被 `.gitignore` 忽略）：

```bash
cd drone-dispatch-server
docker compose up -d mysql      # 只起数据库；空卷首启执行 docker/mysql/init/01-dump.sql
mvn spring-boot:run             # 默认 dev profile（读 application-dev.yml），起在 8080 端口
```

日常开发更省事的是 `dev-server.bat`：先确保 mysql 容器就绪，再以 dev profile 启动后端，Ctrl+C 停止。

不用容器时的备选路径（需自备 MySQL 8.4）：

```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS drone_dispatch DEFAULT CHARSET utf8mb4;"
mysql -u root -p drone_dispatch < db/schema.sql
mysql -u root -p drone_dispatch < db/seed-config.sql
mysql -u root -p drone_dispatch < db/seed-dict.sql
mysql -u root -p drone_dispatch < db/seed-pricing.sql
```

（`db/` 下的 `alter-*.sql` 是从旧结构迁移用的，新建库执行 `schema.sql` 即可。）

环境变量一律不入库，缺省值仅供本地开发：

| 变量 | 何时需要 | 说明 |
| --- | --- | --- |
| `DB_PASSWORD` | 总是 | MySQL 业务账号口令 |
| `APP_JWT_SECRET` | `prod` 必需 | JWT 签名密钥；本地可省，`prod`/`production` 下用默认值会拒绝启动 |
| `APP_WECHAT_ENABLED` | 用真实微信登录 | 默认 `false`；未开启时微信接口返回明确业务错误 |
| `WX_APP_ID` / `WX_APP_SECRET` | 用真实微信登录 | 公众号或测试号的 AppID / AppSecret；secret 只能从这里注入 |
| `APP_SMS_DEMO_CODE` / `APP_SMS_DEMO_EXPOSE` | 否 | 短信演示通道，默认 `123456` / `true`；接真实服务商前必须关掉，见 `SmsCodeService` 的 TODO |

```bash
cd drone-dispatch-server
mvn spring-boot:run          # 默认 dev profile（读 application-dev.yml），起在 8080 端口
mvn -DskipTests compile      # 仅编译验证

# 生产口径（读 application-prod.yml）：需先注入 DB_URL / DB_USERNAME / DB_PASSWORD /
# APP_JWT_SECRET / APP_CORS_ORIGINS，任一缺失即启动失败
mvn spring-boot:run -Dspring-boot.run.profiles=prod
```

微信登录从零跑通的完整步骤（申请测试号、内网穿透、授权域名、逐项排错）见 H5 仓的
[`docs/测试号快速跑通.md`](../drone-dispatch-h5/docs/测试号快速跑通.md)。

## 已实现接口

| 域 | 代表端点 | 鉴权 |
|---|---|---|
| 运维 | `GET /api/health`、`GET /api/demo/error` | 否 |
| 鉴权 | `POST /api/auth/login`、`GET /api/auth/me` | login 匿名；/me 需 token |
| 场地 | `GET/POST /api/venues`、`GET/PUT/DELETE /api/venues/{id}`；H5 匿名只读 `GET /api/h5/venues` | 管理端需 token；`/api/h5/venues` 匿名（只返回启用且未删除） |
| 档期 | `GET/PUT /api/schedule/global`、`GET /api/schedule/month`、`GET /api/schedule/days/{date}`、`PUT /api/schedule/days/{date}/slots` / `closed` / `note`、`GET /api/schedule/public` | 管理端需 token；`/public` 匿名只读 |
| 计价 | `GET /api/pricing/groups`、`PUT /api/pricing/groups/{group}`、`PUT /api/pricing/rules/{id}`、`GET/PUT /api/pricing/custom`，匿名只读 `GET /api/pricing/public` / `group-status` / `refund-rules` | 写仅 ADMIN；只读登录或匿名 |
| 支付 | `GET/PUT /api/payment-config` | 是（写 ADMIN） |
| 字典 | `/api/dict/types`、`/api/dict/{dictCode}/items` 等 8 个端点 | 是（写 ADMIN） |
| 用户 | `GET /api/users`（users + 订单聚合，手机号脱敏，按累计消费降序） | 是 |
| H5 鉴权 | `POST /api/h5/auth/wechat-login`、`/sms/code`、`/sms/login`，`GET /api/h5/auth/me`，`POST /api/h5/user/wechat-profile`、`/bind-phone`、`/bind-wechat` | 登录与发码匿名；其余需 user token（与管理端令牌互不通用） |
| H5 申请草稿 | `PUT/GET/DELETE /api/h5/apply-draft`（每用户一份，覆盖式保存；GET 无草稿时 `data=null`，DELETE 幂等） | 是（user token，**不进**匿名白名单） |

统一口径：所有响应为 `{ code, message, data }` 信封；业务 / 校验错误走 HTTP 200 + `body.code`，协议与路由级错误（未认证 401、路径不存在 404、方法不支持 405、内容类型不支持 415）返回真实 HTTP 状态。入参长度与领域语义校验都在 Service 层（`common/InputLimits` + 各域校验），不依赖前端控件限制。

代码按 `controller / service / repository / entity / dto / common / config / security` 分层：统一返回体 `Result`、全局异常处理（`GlobalExceptionHandler` + `BusinessException`/`UnauthorizedException`）、JWT 拦截器与登录上下文（`JwtAuthInterceptor` / `LoginUserHolder`）、CORS 白名单、首次启动默认管理员初始化（`DataInitializer`，仅 `admin_users` 为空时执行一次）。用户端是另一套身份域：`H5AuthInterceptor` / `H5LoginUserHolder`，承载 `/api/h5/**`，令牌带 `typ=user`，两套拦截器互相拒绝对方的令牌（避免 `users.id` 撞 `admin_users.id` 导致越权）。持久层当前用 `JdbcTemplate` 直写 SQL，后续可平滑替换为 MyBatis/JPA 而不动 service 层。

## 规划中的服务端职责（待定）

- 用户端 API：微信登录（已实现，见上表 `/api/h5`）、计价配置、档期查询、下单、支付、退款试算/申请、评价
- 管理端 API：登录鉴权、订单流转（接单/拒单/开始/完成）、退款审批、档期与配置、场地字典
- 数据存储：库表结构、迁移、种子数据（替代原型里的 `mock-server/data/db.json`）
- 第三方集成：微信支付 / 微信登录 / 高德地图 / OSS —— 原型阶段均为模拟，正式版在此接入

## 与原型的关系

`drone-dispatch-prototype/mock-server/server.js` 是当前唯一的 API 实现（61 个路由，JSON 文件持久化），
服务端第一步就是**把这套接口契约接过来**（以原型 mock-server 的路由实现与本仓 `controller` 层为准，内部 PRD 设计文档不随仓库公开），保证 `drone-dispatch-web/`、`drone-dispatch-h5/` 指向真实服务端后行为不变。

## 容器化部署（仅验证部署形态）

日常开发**不要**用这套：后端在本机以 dev profile 跑（见「本地运行」），容器只负责 MySQL。

```bash
docker compose --profile container up -d --build   # 起 mysql + 后端容器
docker compose --profile container down
```

- 默认 `docker compose up -d` **只启动 mysql**；`server` 服务挂在 `container` profile 下，不会被误启。
- 容器内后端固定 `prod` profile（见 `Dockerfile`），与本机 dev 调试互不干扰；两者都占 8080，不能同时启动。
- 后端镜像基于本机 `mvn package` 产物（`target/*.jar`），所以 `--build` 前需先打包。
- 环境变量：整体容器化部署必须注入 `DB_PASSWORD`、`MYSQL_ROOT_PASSWORD`、`APP_JWT_SECRET`、`APP_CORS_ORIGINS`；compose 默认值仅供本地演练。

### 数据库容器

- `mysql:8.4`，宿主 3306（可用 `MYSQL_PORT` 覆盖），卷 `mysql-data`；空卷首启执行 `docker/mysql/init/01-dump.sql`（19 张表 + 种子数据）。
- 口令变量统一为 `DB_PASSWORD`（MySQL 容器与后端共用），root 口令用 `MYSQL_ROOT_PASSWORD`。
- 数据持久化：`docker compose down` 不丢，`down -v` 才丢（下次启动会重新初始化）。
