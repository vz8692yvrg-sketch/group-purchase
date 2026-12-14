# 社区团购（生鲜自提）拼团系统 · group-purchase

> 《软件开发综合实训》期末考核项目　案例三（难度 ★★★）
> 2 人组：组长（架构 / 后端核心 / 报告） + 成员（后端业务 / 测试 / 视频）

## 1. 项目简介

社区团长开团、居民在倒计时内参团、付款后统一配送至自提点、居民凭核销码自提。
系统的核心矛盾是「限时 + 限量」，因此在实现上重点处理了：

- **库存并发**：Redis Lua 原子预扣 + MySQL 条件更新（CAS）双保险，超卖不可能发生；
- **限时限量 + 成团门槛**：倒计时内全程可参团，闸门是库存与截止时间；付款后订单进 `1 拼团中`，已付款人数达到成团目标才成团、订单转 `2 待提货`；到点仍没成团的，订单先统一转 `6 拼团失败`，再由兜底扫描逐单原路退款；
- **幂等**：支付回调（`uk_out_trade_no`）、核销（`uk_order_id`）、一人一单（`uk_activity_user`）三处落库级幂等；
- **缓存三大问题**：空值缓存防穿透、SETNX 互斥重建防击穿、TTL 抖动防雪崩；
- **限流**：Redis ZSet 滑动窗口 + Lua，下单接口 5 次/秒/人，超限返回 429。

### 限时规则怎么落地

「限时」不是页面上放个倒计时那么简单，落到了三层：

1. **开团限时**：团长只能选 1/3/6/12/24 小时，服务端再校验一次，单场超过 24 小时直接返回
   `40001 单场团购最长 24 小时`，避免"限时团购"变成长销商品。
2. **时间驱动状态**：`SettleService` 每 30 秒扫描，`status=0` 到点自动置为进行中，
   `status=1` 过截止时间置为已结束：已成团的已付款订单保持待提货，没成团的整场转
   `6 拼团失败`，随后兜底扫描逐单退款（`6 → 5`）并回补库存；
   同时关闭未支付订单并回补其占用的库存；
   团长/管理员「提前终止」才逐单退款。与支付回调共用 `casStatus`，
   重复执行不会重复结算。
3. **倒计时以服务端为准**：详情接口返回 `serverTime`，前端用它与本机时间的差做校准，
   用户改系统时间也不会出现"页面能买、下单被判已结束"；下单时 `assertOnSale` 再校验一次，
   前端倒计时只是展示。

## 2. 技术栈

| 层次 | 选型 | 版本 |
| --- | --- | --- |
| 语言 | Java | 17 |
| 框架 | Spring Boot | 3.2.5 |
| 持久层 | MyBatis + PageHelper | 3.0.3 / 2.1.0 |
| 数据库 | MySQL（InnoDB / utf8mb4） | 8.0.41 |
| 缓存 | Redis（StringRedisTemplate + Lua） | 7.4.11 |
| 安全 | Spring Security + JWT（jjwt） | 0.12.5 |
| 接口文档 | Knife4j（OpenAPI 3） | 4.5.0 |
| 导出 | EasyExcel | 3.3.4 |
| 测试 | JUnit 5 + Mockito + MockMvc + JaCoCo | 0.8.11 |
| 前端 | React 18 + TypeScript 5.6 + Vite 5 + Ant Design 5 + axios | — |
| 构建 | Maven（后端）/ npm + tsc（前端） | 3.9.16 / 5.6.3 |

## 3. 目录结构

```
group-purchase/
├── server/                       # 后端
│   ├── src/main/java/com/campus/groupbuy/
│   │   ├── common/               # Result / 错误码 / 全局异常 / 分页 / 状态机
│   │   ├── config/               # 安全、Redis、Knife4j
│   │   ├── security/             # JWT 工具、过滤器、当前用户
│   │   ├── controller/           # 16 个控制器，49 个 RESTful 接口
│   │   ├── service/              # 业务接口与实现
│   │   ├── mapper/               # MyBatis 接口（含 6 处动态 SQL）
│   │   ├── entity/ dto/ vo/      # 三层数据对象，隔离 DB 与接口契约
│   │   └── constant/             # Redis key 规范
│   ├── src/main/resources/
│   │   ├── application.yml       # 公共配置（含多环境 profile 切换）
│   │   ├── mapper/*.xml          # 动态 SQL
│   │   └── db/schema.sql data.sql# 一键建库 + 演示数据
│   └── src/test/java/            # 9 个单测类 + 9 个集成测试类，共 107 个用例
├── web/                          # 前端（React 18 + TypeScript + Vite + AntD）
│   ├── src/types.ts              # 接口契约类型（Result / PageResult / ActivityVO / OrderVO …）
│   ├── src/api.ts                # axios 实例 + 泛型 get/post 封装 + 401 处理
│   ├── src/pages/                # 登录 / 活动列表 / 详情 / 订单 / 团长工作台 / 后台管理（均为 .tsx）
│   ├── src/constants.ts          # 活动状态、订单状态等公共常量
│   ├── public/img/               # 40 个商品的封面图（1.jpg … 40.jpg，与 product.cover_img 对应）
│   ├── tsconfig.json             # strict 模式，构建前先 tsc --noEmit
│   └── shot.cjs                  # 无头浏览器批量截图脚本（生成报告用图）
├── docs/                         # 选题表、ER 图、表结构、接口清单、报告、截图
└── README.md
```

## 4. 环境要求

- JDK 17（项目已按 17 编译，`maven-compiler-plugin release=17`）
- Maven 3.6+
- MySQL 8.0（字符集 utf8mb4）
- Redis 7.x（Windows 可用 msys2 版，监听 6379）
- Node.js 18+（前端）

## 5. 启动步骤

### 5.0 一键启停（Windows，推荐）

项目根目录提供了双击即可运行的脚本：

| 文件 | 作用 |
| --- | --- |
| `一键启动.bat` | 检查并启动 MySQL / Redis（未运行时）、后端 8080、前端 5173 |
| `一键停止.bat` | 停止后端与前端（MySQL、Redis 默认保留） |
| `一键重启.bat` | 停止后重新启动 |
| `一键状态.bat` | 查看 3306 / 6379 / 8080 / 5173 的监听状态 |

也可以在终端中直接调用（支持 `start -Build` 强制重新打包、`stop -StopRedis` 同时停 Redis）：

```bash
powershell -NoProfile -ExecutionPolicy Bypass -File scripts\app.ps1 start
powershell -NoProfile -ExecutionPolicy Bypass -File scripts\app.ps1 status
powershell -NoProfile -ExecutionPolicy Bypass -File scripts\app.ps1 stop
```

脚本说明：工具路径优先读取 `JAVA_HOME` / `MAVEN_HOME` / `NODE_HOME` / `REDIS_HOME`，
找不到时回退到本机已知路径与 `PATH`；日志写入 `logs/`，PID 写入 `.run/`；
**不会**自动执行 `schema.sql` / `data.sql`（`schema.sql` 会删库），也不会停止 MySQL。

### 5.1 初始化数据库

```bash
mysql -uroot -p123456 --default-character-set=utf8mb4 -e "source D:/group-purchase/server/src/main/resources/db/schema.sql"
mysql -uroot -p123456 --default-character-set=utf8mb4 -e "source D:/group-purchase/server/src/main/resources/db/data.sql"
```

`schema.sql` 开头会 `DROP DATABASE IF EXISTS group_purchase`，可重复执行。
`data.sql` 生成 52 个用户、40 个商品、24 个自提点、42 个活动（40 场历史 + 2 场待开始）、600 条订单（满足导出 ≥500 行要求）。

> 已有库升级不要重跑 `schema.sql`（会清库），按顺序执行增量脚本：
> `db/migration_v2.sql`（商品描述/单位 + 公告表）、`db/migration_v3.sql`（优惠券/售后/佣金四张表 + 订单抵扣字段 + 自提点佣金比例）。

### 5.2 启动 Redis

```bash
cd D:\app\app2\Redis\Redis-7.4.11-Windows-x64-msys2-with-Service
redis-server.exe redis.conf
# 或直接运行项目根目录的 一键启动.bat（会自动拉起 Redis）
redis-cli ping   # 期望 PONG
```

> 这个 msys2 版 `redis-server.exe` 不认 Windows 绝对路径：传 `D:\...\redis.conf` 会被拼成
> `/工作目录/D:\...\redis.conf`，报 `Fatal error, can't open config file`。
> 必须先切到 Redis 目录，只传相对文件名 `redis.conf`。`scripts\app.ps1` 已按这种方式启动，
> 直接双击一键脚本即可。

### 5.3 注入环境变量（必做）

数据库密码与签名密钥不再写入仓库，启动后端前需通过环境变量注入：

| 变量 | 说明 |
| --- | --- |
| `MYSQL_PASSWORD` | MySQL 连接密码 |
| `JWT_SECRET` | JWT 签名密钥，至少 32 字节 |
| `PAY_SECRET` | 模拟支付网关的 MD5 密钥 |

```bash
# Git Bash
export MYSQL_PASSWORD='你的数据库密码'
export JWT_SECRET='至少32字节的随机字符串'
export PAY_SECRET='支付回调签名密钥'
```

```powershell
# PowerShell
$env:MYSQL_PASSWORD='你的数据库密码'
$env:JWT_SECRET='至少32字节的随机字符串'
$env:PAY_SECRET='支付回调签名密钥'
```

> `一键启动.bat` 在本地演示时会在变量未设置的情况下自动填入与初始化脚本一致的演示值；
> 生产环境请务必显式注入，未注入时 JWT/支付密钥会回退为临时随机值并打印 WARN 日志。

### 5.4 启动后端

```bash
cd D:\group-purchase\server
mvn clean package -DskipTests
java -jar target/group-purchase-server-1.0.0.jar
```

- 服务端口：8080
- 接口文档：http://localhost:8080/doc.html

### 5.5 启动前端

```bash
cd D:\group-purchase\web
npm install
npm run dev          # http://127.0.0.1:5173
npm run typecheck    # 只跑类型检查（tsc --noEmit）
npm run build        # 先 tsc --noEmit，再 vite build 输出 dist/
```

Vite 已配置 `/api` 代理到 `http://localhost:8080`，无需处理跨域。

前端为 TypeScript 工程（`strict: true`）：接口契约统一放在 `src/types.ts`，请求统一走 `src/api.ts` 的泛型 `get<T>() / post<T>()`，响应体在 `api.ts` 里解包为业务数据，页面只面对具体类型，不再接触 `code / message` 这些传输层字段。

### 5.6 Docker Compose 一键部署

四个容器：`mysql`（8.0）、`redis`（7.4）、`server`（JDK17 + jar）、`web`（nginx 托管 dist 并反代 `/api`）。前后端各自多阶段构建，产物镜像不含 Maven / Node / node_modules。

**前置条件**：Docker Desktop 已启动（WSL2 后端）；国内网络需在 Docker Engine 配置镜像加速，否则 `docker.io` 拉取会超时：

```json
{ "registry-mirrors": ["https://docker.m.daocloud.io"] }
```

**一键启动**：

```bash
cd D:\group-purchase
docker compose up -d --build      # 首次构建约 6—10 分钟（含依赖下载），之后秒级
docker compose ps                 # 四个服务应全部 healthy
```

**访问地址**：

| 入口 | 地址 | 说明 |
| --- | --- | --- |
| 前端 | http://localhost | 容器 80 → nginx，静态页 + `/api` 反代 |
| 接口文档 | http://localhost:8088/doc.html | 后端直连端口（不经 nginx） |
| MySQL | 127.0.0.1:3307 | 仅回环，供 Navicat 查看容器库 |
| Redis | 127.0.0.1:6380 | 仅回环 |

> 容器入口用 80 而不是 8080，是为了不和本机开发环境（后端 8080、Vite 5173）抢端口，两套环境可以同时跑。

**数据库初始化**：`schema.sql` / `data.sql` 挂载到 `/docker-entrypoint-initdb.d`，只在数据卷为空的首次启动执行，顺序由 `01-` / `02-` 前缀保证。改过脚本或想还原演示数据，需连卷一起删：

```bash
docker compose down -v && docker compose up -d --build
```

**配置注入**：容器内以 `prod` profile 启动，密码与密钥全部走环境变量，默认值仅用于课程演示：

```bash
# 覆盖默认值（PowerShell 示例），改完 docker compose up -d 生效
$env:JWT_SECRET='至少32字节的随机字符串'
$env:PAY_SECRET='支付回调签名密钥'
$env:MYSQL_ROOT_PASSWORD='数据库密码'
```

`application-prod.yml` 中 `useSSL=true`、且 `MYSQL_DB` / `REDIS_PASSWORD` 为必填占位；容器内 MySQL 未开 SSL，因此 compose 用 `SPRING_DATASOURCE_URL` 整条覆盖连接串，业务代码与 profile 文件均未改动。

**镜像体积**：`group-purchase/server:1.0.0` 约 575MB（JRE 底座 + 74MB jar），`group-purchase/web:1.0.0` 约 110MB。

**离线交付**（答辩机无外网时用）：

```bash
# 已导出到 release/group-purchase-images.tar.gz（四个镜像，约 439MB）
docker load -i release/group-purchase-images.tar.gz
docker compose up -d          # 无需 --build，直接用导入的镜像启动
```

`release/` 不进提交 zip（`make_zip.ps1` 已排除），单独用 U 盘或网盘交付；镜像里已包含 mysql 8.0 与 redis 7.4，目标机器不必再拉任何基础镜像。

## 6. 演示账号

密码统一为 `123456`。

| 账号 | 角色 | 说明 |
| --- | --- | --- |
| admin | ADMIN | 平台管理员，后台管理：团购管理（全平台活动，可取消 / 提前结束）、订单管理、商品管理（原价定义权）、自提点管理（佣金比例 / 启停）、用户管理（封禁 / 解封）、公告、优惠券、售后审核、运营看板、团长排行、导出 Excel |
| leader01 / leader02 | LEADER | 自提点 1 / 2 团长，工作台：发起团购（可选平台商品，也可自己上架新商品；团购价须低于原价）、我的团购（点商品图看详情 / 可取消 / 提前结束）、参团居民订单（分拣 / 核销）、我的佣金、我的自提点（维护名称 / 地址） |
| leader03 ~ leader24 | LEADER | 自提点 3~24 团长 |
| user03 ~ user29 | RESIDENT | 居民，可参团、支付、取消、领券、申请售后、查看核销码 |

### 6.1 三角色权限边界

三条铁律：**平台商品的原价 / 上下架由管理员统一维护（团长开团时可自己上架商品，上架即生效并同步进平台商品池），退款审批权只在管理员，核销交付权只在团长。**

| 功能 | 居民 RESIDENT | 团长 LEADER | 管理员 ADMIN |
| --- | --- | --- | --- |
| 创建商品（开团时顺手自建）/ 定原价 | ✗ | ✓（自建商品立即上架） | ✓ |
| 商品上下架 / 编辑 | ✗ | ✗ | ✓（独占） |
| 开团（选品 + 团购价低于原价） | ✗ | ✓（仅本自提点） | ✗ |
| 活动状态变更 | ✗ | ✓（仅本点位活动） | ✓（全平台任意活动） |
| 下单 / 支付 / 取消订单 | ✓（仅本人订单） | ✗ | ✗ |
| 领券 / 用券 | ✓ | ✗ | ✗ |
| 发起售后申请 | ✓（仅本人订单） | ✗ | ✗ |
| 售后审批与退款 | ✗ | ✗ | ✓（独占） |
| 分拣单 / 核销提货码 | ✗ | ✓（仅本点位，独占） | ✗ |
| 查看订单 | 仅自己的 | 仅本点位的 | 全平台 |
| 自提点信息 | 只能选择绑定 | 维护自己的名称 / 地址 | 查看全部 + 佣金比例 + 启停 |
| 佣金 | ✗ | 看自己的（只读） | 设比例 + 全平台明细 / 排行 |
| 用户账号管理 | ✗ | ✗ | ✓（不能操作自己与管理员账号） |

> 提前终止进行中的活动（团长限本点位、管理员不限）会复用结算逻辑：已支付订单逐单自动退款、未支付订单关闭。
> 「已结束」只能由倒计时到点自动收团，任何角色都不能手动设置；成团与否按「已付款人数 ≥ 成团目标」自动判定，成团后订单才转待提货。
> 管理员下架商品会立刻停止接单：待开始的团取消，进行中未成团的团终止并逐单退款，已成团的团正常收团（已付款订单保持待提货，仍可核销）。

## 7. 接口一览（52 个）

| 方法 | 路径 | 说明 | 权限 |
| --- | --- | --- | --- |
| POST | /api/auth/register | 注册（只能注册居民/团长） | 公开 |
| POST | /api/auth/login | 登录，返回 access + refresh（封禁账号拒绝） | 公开 |
| POST | /api/auth/refresh | 刷新令牌（封禁账号拒绝） | 公开 |
| GET | /api/users/me | 当前用户信息 | 登录 |
| GET | /api/products | 在售商品列表 | 登录 |
| GET | /api/products/{id} | 商品详情（团长点商品图查看） | 登录 |
| POST | /api/leader/products | 团长开团时自己上架商品（直接上架） | LEADER |
| GET | /api/activities | 活动组合条件分页 | 公开 |
| GET | /api/activities/{id} | 活动详情（走缓存） | 公开 |
| GET | /api/activities/{id}/participants | 已参团成员（头像墙，昵称脱敏） | 登录 |
| POST | /api/activities | 团长开团（团购价必须低于商品原价） | LEADER |
| PATCH | /api/activities/{id}/status | 活动状态变更（状态机；1→3 自动退款） | LEADER（本点位）/ ADMIN（全平台） |
| POST | /api/orders | 参团下单（限流 + 预扣 + CAS） | RESIDENT |
| GET | /api/orders | 我的订单分页 | RESIDENT |
| GET | /api/orders/{id} | 订单详情 | RESIDENT（本人） |
| POST | /api/orders/{id}/cancel | 取消未支付订单 | RESIDENT（本人） |
| POST | /api/payments/callback | 支付回调（验签 + 幂等） | 公开（验签） |
| GET | /api/payments/sign | 生成回调签名（演示用，仅本人订单） | RESIDENT |
| GET | /api/verify-tasks | 本自提点待核销 | LEADER |
| GET | /api/leader/orders | 本自提点居民的参团订单（按活动、状态筛选） | LEADER |
| POST | /api/orders/{id}/verify | 核销提货（幂等） | LEADER |
| GET | /api/leader/pickup-point | 我的自提点（含佣金比例，只读） | LEADER |
| PUT | /api/leader/pickup-point | 维护我的自提点名称 / 地址 | LEADER |
| GET | /api/admin/pickup-points | 全部自提点（含团长信息） | ADMIN |
| PUT | /api/admin/pickup-points/{id}/commission-rate | 设置佣金比例（0~50%） | ADMIN |
| PATCH | /api/admin/pickup-points/{id}/status | 启用 / 停用自提点（停用后不能开新团） | ADMIN |
| GET | /api/admin/users | 用户分页（用户名 / 姓名 / 手机号搜索） | ADMIN |
| PATCH | /api/admin/users/{id}/status | 封禁 / 解封（不能操作自己与管理员） | ADMIN |
| GET | /api/admin/stats/overview | 运营看板 | ADMIN |
| GET | /api/admin/stats/leaders | 团长业绩排行 | ADMIN |
| GET | /api/admin/stats/refunds | 退款对账明细 | ADMIN |
| GET | /api/admin/stats/export | 导出订单 Excel | ADMIN |
| GET | /api/admin/stats/orders | 全平台订单分页（按活动、商品、状态筛选） | ADMIN |
| GET | /api/coupons | 可领取的优惠券列表 | RESIDENT |
| POST | /api/coupons/{id}/receive | 领取优惠券（每人每券限 1 张，CAS 扣总量） | RESIDENT |
| GET | /api/my-coupons | 我的券分页（未使用 / 已使用 / 已过期） | RESIDENT |
| GET | /api/my-coupons/usable?amount= | 当前订单金额下可用的券 | RESIDENT |
| GET | /api/admin/coupons | 后台券列表（按名称、状态筛选） | ADMIN |
| POST | /api/admin/coupons | 发行优惠券 | ADMIN |
| PUT | /api/admin/coupons/{id} | 修改优惠券 | ADMIN |
| PATCH | /api/admin/coupons/{id}/status?status= | 上架 / 下架券 | ADMIN |
| DELETE | /api/admin/coupons/{id} | 删除券（已被领取则拒绝） | ADMIN |
| POST | /api/refunds | 提交售后申请（仅已支付/待提货订单，一单一申请） | RESIDENT / LEADER / ADMIN（本人） |
| GET | /api/refunds/mine | 我的售后记录 | RESIDENT |
| GET | /api/admin/refunds?status=&keyword= | 后台售后列表 | ADMIN |
| POST | /api/admin/refunds/{id}/audit | 审核售后（通过则退款 + 退券 + 作废佣金） | ADMIN |
| GET | /api/admin/refunds/pending-count | 待审核售后数量（红点） | ADMIN |
| GET | /api/leader/commissions | 我的佣金明细 | LEADER |
| GET | /api/leader/commissions/summary | 我的佣金汇总（待结 / 已结 / 作废） | LEADER |
| GET | /api/admin/commissions | 全平台佣金明细 | ADMIN |
| GET | /api/admin/commissions/summary | 全平台佣金汇总 | ADMIN |
| GET | /api/admin/commissions/rank | 团长佣金排行 | ADMIN |

> `GET /api/activities` 支持 `scope=mine`：团长在「我的团购」里只查到自己发起的活动。
> 购物链路（下单 / 支付 / 领券 / 售后发起）对所有登录用户开放——团长和管理员也是小区住户，同样能参团购物；/leader 与 /admin 仍按角色隔离，越权访问返回 403。
> 前端路由同样按角色隔离：居民 / 团长 / 管理员直接敲 URL 也进不了对方的页面，后端注解鉴权兜底。

### 7.1 交易闭环规则（优惠券 / 售后 / 佣金）

**优惠券**

- 三种类型：无门槛券（门槛 0）、满减券（满 X 减 Y），每人每券限领 1 张（`uk_coupon_user` 唯一索引兜底）。
- 发放用 CAS：`UPDATE coupon SET received = received + 1 WHERE id = ? AND received < total`，抢不到直接返回「已抢光」，不会超发。
- 下单时后端重算抵扣：校验券归属、未使用、券未下架、当前时间在有效期内、订单金额 ≥ 门槛；抵扣金额取 `min(券面额, 订单金额)`，实付最低 `0.01`，防止 0 元单。
- 下单成功即把券置为已使用并绑定 `order_id`；取消订单或售后通过都调用 `releaseByOrder` 把券退回未使用状态，可再次使用。

**售后**

- 只有 `已支付(1)` 和 `待提货(2)` 的订单能申请；`order_id` 唯一索引保证一单一申请。
- 审核通过时在一个事务里做五件事：订单置 `5 已退款`、写 `refund_record` 流水、回补活动库存、退还优惠券、该单佣金置 `2 作废`。
- 已核销、已退款的订单都不允许再申请。

**团长佣金**

- 计提基数 = 订单**实付金额**（用券后），比例取 `pickup_point.commission_rate`（默认 5%），支持按自提点差异化。
- 付款回调时 `issueForActivity` 用 `INSERT ... SELECT ... ON DUPLICATE KEY UPDATE` 批量计提，状态 `0 待结算`；重复触发幂等。
- 团长核销提货后转 `1 已结算`；订单退款则转 `2 已作废`，不计入团长收益。
- 团长工作台「我的佣金」可看三类汇总与逐单明细，管理员后台可看全平台佣金与团长排行。

## 8. 测试与压测

```bash
cd D:\group-purchase\server
mvn test           # 196 个用例，全部通过
```

- 单元测试 13 个类（JUnit 5 + Mockito）：状态机、JWT、认证、活动、下单、支付、核销、收团、缓存、优惠券、售后、佣金、个人中心
- 集成测试 11 个类（MockMvc + 真实 MySQL + 真实 Redis）：认证 / 活动 / 订单 / 商品 / 公告 / 分拣单 / 统计导出 / 缓存穿透 / 个人中心 / 角色边界 / 鉴权越权
- 鉴权与越权测试（`AuthGuardApiTest` 21 例 + `RoleBoundaryApiTest`）覆盖：未登录 401、伪造令牌、居民访问后台与团长接口 403、
  对非本人订单操作被拒，以及团长 / 管理员可正常参团购物（本轮修复的回归用例）
- 集成测试使用 `src/test/resources/application-test.yml` 中的测试专用库/Redis 与测试密钥，不依赖开发环境变量
- 覆盖率报告：`target/site/jacoco/index.html`，整体行覆盖 73.0%（1362/1866），`service.impl` 73.1%（578/791），
  核心交易 Service（活动 74% / 下单 57.6% / 支付 77.8% / 核销 97.1% / 券 60.6% / 售后 84.1% / 佣金 100%）均不低于 50%

压测脚本：`docs/stress.py`（200 线程抢 1000 库存）

```bash
python docs/stress.py
```

实测结果：1000 次请求全部成功、活动 `sold = 1000`、订单表 1000 行、无超卖，QPS ≈ 212；
缓存击穿场景 100 并发同时访问过期 key，数据库回源 1 次。

## 9. 已知问题与说明

1. **未引入消息队列**：任务书允许「延迟任务或定时扫描，二者需说明取舍」。本项目为单机部署、活动量级千级，
   30 秒一轮的定时扫描成本远低于引入 RabbitMQ/Kafka 的运维成本，故选择 `@Scheduled` 扫描。
   若上云多实例，扫描需加分布式锁或换 MQ 延迟消息。
2. **支付为本地模拟网关**：回调使用 MD5 验签（`orderId|outTradeNo|amount|secret`），生产需换 RSA2 与真实网关。
3. **压测用户为临时数据**：压测会在 `sys_user` 里插入 1000 个 `stressXXXX` 账号与一个 id=100 的活动，
   重跑 `schema.sql + data.sql` 即可还原干净数据。
4. **Redis 未注册为 Windows 服务**：注册服务需要管理员权限，现已提供 `启动Redis.bat` 手动启动。
5. **商品封面图仅用于课程演示**：`web/public/img/` 下的 40 张图片来自网络公开的电商/图库素材，
   已压缩至 800px 宽，仅用于本课程作业的界面演示，不用于任何商业用途。
6. **优惠券与佣金为教学简化版**：一单只能用一张券、不支持叠加与随机券包；佣金只做计提与结算标记，
   没有提现审批与打款流程，佣金比例按自提点配置，不做阶梯分成。
