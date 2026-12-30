# 校园实验室设备借用系统

《Java EE 及高级开发课程设计》个人项目仓库（一人一题）。

| 项目 | 内容 |
|---|---|
| 选题编号 | 5C |
| 题目名称 | 校园实验室设备借用 |
| 学号 / 姓名 | 24110741102 / 陈自维 |
| 技术基线 | Java EE 8（`javax.*`）+ Servlet 4.0 + JSP 2.3 / JSTL 1.2 + Tomcat 9 + JDK 8 + Maven + MySQL 8 |

## 1. 项目简介

面向高校实验室的设备借用登记场景：学生在线查看设备台账并提交借用申请，教师/管理员审批、确认借出并办理归还，全过程留痕可查。系统覆盖「登录 → 浏览设备 → 申请借用 → 审批 → 借出 → 归还 → 操作日志」的完整业务闭环。

### 核心业务规则

1. 借用开始日期不得早于当天；归还日期必须晚于开始日期，单次借用最长 30 天；借用事由不少于 5 个字。
2. 维修中（`UNDER_REPAIR`）、已借完（`OUT_OF_STOCK`）的设备不可申请，申请数量不得超过当前可借数量。
3. **审批通过时才扣减库存**，扣减后设备状态由可借数量派生：可借用（`AVAILABLE`）→ 库存紧张（`LOW_STOCK`）→ 已借完（`OUT_OF_STOCK`）。
4. 同一申请只能被处理一次（SQL 带前置状态条件校验），重复审批/重复归还返回业务提示而不覆盖状态。
5. 归还时库存加回，且不得超过总库存，状态重新派生。
6. 学生只能查看自己的申请；审批、确认借出、归还仅限教师与管理员。
7. 所有写操作（提交申请、撤回申请、批准、驳回、确认借出、归还、到期扫描）都在显式数据库事务内完成，状态更新与操作日志要么同时提交、要么同时回滚；设备表使用 `version` 乐观锁防止并发超借。
8. 同一申请人对同一设备不得存在时间段重叠的有效申请（`PENDING` / `APPROVED` / `BORROWED` / `OVERDUE`），按闭区间判断（首尾日期相同也算重叠）；提交申请时锁申请人行，同一申请人并发提交的重叠申请只会成功一笔。
9. 申请人只能撤回本人「待审批」状态的申请；撤回后状态为「已撤回」（`CANCELLED`），不可再被审批，不影响库存。
10. 借用到期前 2 天（含当天）生成站内到期提醒；到期未还（应还日期早于当天）由定时扫描自动标记为「已逾期」（`OVERDUE`），列表红色突出、可按「已逾期」筛选并显示逾期天数；逾期申请仍可归还入库，归还日志注明逾期天数。
11. 统计报表口径（FR-24）：借用次数、按类别/实验室统计与热门设备排行只计已确认借出的申请（`BORROWED` / `OVERDUE` / `RETURNED`），不含待审批、已批准未借出、已驳回与已撤回；当前借出=`BORROWED`+`OVERDUE`，逾期=`OVERDUE`；汇总的申请总数与待审批数统计全部状态；起止日期按申请提交时间 `applied_at` 筛选且含起止日；仅教师与管理员可查看。
12. CSRF 防护：每个会话有独立的随机 `csrfToken`，登录页与全部 POST 表单（申请、撤回、审批/借出/归还、到期扫描、提醒已读、设备台账、用户管理）都以隐藏字段携带；`CsrfFilter` 对 POST/PUT/DELETE/PATCH 统一校验，缺失、伪造或跨会话的令牌返回 403 且不产生任何数据变更；登录成功后随新会话更换令牌，登录失败保留会话可直接重试。

### 当前实现状态

| 功能模块 | 状态 | 说明 |
|---|---|---|
| 登录 / 注销、会话管理 | 已实现 | 三角色（ADMIN / TEACHER / STUDENT），登录后换新会话防会话固定；口令 PBKDF2-HMAC-SHA256 加盐摘要，连续失败 5 次锁定 10 分钟，旧无盐摘要登录后自动升级 |
| 设备清单与关键字检索 | 已实现 | 按名称 / 类别 / 实验室搜索 |
| 借用申请 | 已实现 | 日期、数量、事由校验，同设备时段重叠校验（FR-15），事务写入并记录日志 |
| 审批（批准 / 驳回 / 确认借出） | 已实现 | 状态机约束 + 乐观锁扣库存 |
| 归还入库 | 已实现 | 库存加回、状态重算、日志留痕 |
| 撤回申请 | 已实现 | `/borrow/cancel`：申请人撤回本人待审批申请，状态改为「已撤回」并写操作日志（FR-14） |
| 借用记录查询与筛选 | 已实现 | 学生仅见本人申请，教师/管理员可见全部，可按状态筛选 |
| 操作日志查询 | 已实现 | 申请页显示最近 6 条；`/log/list` 按动作、操作人、日期范围分页查询（管理员 / 教师） |
| 设备台账管理 | 已实现 | `/equipment/manage`：新增、编辑（总库存不得小于占用）、送修 / 恢复可借（仅管理员） |
| 用户管理 | 已实现 | `/user/manage`：新增账号、停用 / 启用、重置口令（仅管理员；不能停用自己或最后一个管理员） |
| 到期提醒与逾期标记 | 已实现 | 定时任务每 10 分钟扫描（启动后约 5 秒首次）+ 教师/管理员手动触发 `/reminder/scan`：到期前 2 天生成站内提醒（`/notification/read` 标为已读）；到期未还自动转「已逾期」，列表红色行、逾期天数与「已逾期」筛选，统计条给出逾期/即将到期数量，逾期仍可归还入库（FR-21） |
| 统计报表 | 已实现 | `/stats`（仅教师 / 管理员）：申请总数、借用次数、当前借出、逾期未还、待审批 5 项汇总；按设备类别、按存放实验室统计借用次数 / 数量 / 当前借出 / 逾期与条形占比；热门设备 Top N（默认 5，可选 10 / 20，上限 20）；可按起止日期筛选；空数据与非法日期均有明确提示（FR-24） |
| 安全加固（CSRF 与事务统一） | 已实现 | `filter/CsrfFilter`：Session 级同步令牌（32 字节随机数，43 位 URL 安全 Base64），登录页与 17 处 POST 表单隐藏字段 `csrfToken`，校验失败 403 且不进入业务；登录成功后换会话换令牌、登录失败保留会话可重试；TD-06 关闭：驳回与确认借出改为显式事务，状态更新与操作日志同事务回滚/提交 |
| 健康检查 `/health` | 已实现 | 启动自检 + 配置来源 + 构建时间戳 + 表检查 |

> 上表全部模块均已实现，无「规划中」条目；与《需求规格说明书》v0.1.8 的 26 条 FR 状态逐项一致。

## 2. 技术选型摘要

| 层面 | 选择 | 主要理由 |
|---|---|---|
| 运行环境 | JDK 8 + Tomcat 9（Servlet 4.0，`javax.*`） | 课程技术基线为 Java EE 8；Tomcat 9 是最后一代 `javax.*` 容器，避免 Jakarta EE 9 包名迁移带来的无关复杂度 |
| 视图层 | JSP 2.3 + JSTL 1.2 + EL | 与 Servlet 容器天然集成，服务端渲染便于表单回显与权限控制，无需额外前端构建链 |
| 控制层 | 原生 Servlet + 前端控制器基类 `BaseServlet` | 统一登录校验、编码、异常分流；不引入额外框架，结构透明，便于答辩讲清调用链 |
| 业务层 | `service` 包（`BorrowService` / `AuthService` / `EquipmentService` / `UserService` / `LogService` / `ReminderService` / `StatsService`） | 业务规则、权限校验与事务边界集中在 Service，DAO 只做数据访问 |
| 持久层 | 轻量 `JdbcTemplate` + `PreparedStatement` | 课程设计规模下避免 ORM 隐式行为；SQL 全部可见可控，便于讲清索引与事务 |
| 数据库 | MySQL 8（InnoDB，utf8mb4） | 支持事务与行锁，课程与企业均常用 |
| 构建 / 部署 | Maven（WAR）+ Docker 多阶段镜像 + docker-compose | 一键构建、一键起整套环境；数据库参数全部外置 |

完整的选型比选与架构决策见 `docs/设计/架构设计说明书-v0.2.md`；数据模型见《数据库设计说明书》，接口约定见《接口清单》。

## 3. 目录结构

```text
.
├── README.md                     # 本文件
├── DEPLOY.md                     # 部署手册（手工 Tomcat / 云主机 / Docker Compose / 故障排查）
├── AI_LOG.md                     # AI 协作记录（时间、工具、目的、提示要点、产出、采纳情况）
├── pom.xml
├── Dockerfile                    # 多阶段构建：maven 构建 WAR → tomcat:9.0-jdk8 运行
├── docker-compose.yml            # MySQL 8 + 应用一键启动
├── .env.example                  # Compose 环境变量模板
├── conf/
│   └── lab.properties.example    # 数据库配置模板（真实配置文件 conf/lab.properties 不入库）
├── db/
│   ├── 01-schema.sql             # 建库建表（lab_equipment）
│   ├── 02-data.sql               # 初始化数据（演示账号口令为 PBKDF2 加盐摘要）
│   └── 03-demo-overdue.sql       # 答辩/录屏用：预置 1 条已逾期申请与未读提醒（可重复执行）
├── scripts/
│   └── healthcheck.sh            # 部署后一键验证脚本
├── docs/
│   ├── 需求/                     # 选题确认单、需求规格说明书（各版本）
│   ├── 设计/                     # 架构设计说明书、数据库设计说明书、接口清单
│   ├── 测试/                     # 测试用例集、测试报告、缺陷与回归记录、安全自查表
│   └── 答辩/                     # 答辩 PPT、演示脚本、问答手册、AI 使用说明
└── src/main/
    ├── java/com/example/lab/
    │   ├── model/                # 实体与枚举：Equipment、BorrowRequest、User、OperationLog、状态枚举
    │   ├── dao/                  # JdbcTemplate、DBUtil、各实体 DAO
    │   ├── service/              # BorrowService、AuthService、EquipmentService、UserService、LogService、ReminderService、StatsService、PasswordDigest
    │   ├── filter/               # EncodingFilter（统一 UTF-8）、CsrfFilter（CSRF 令牌签发与校验）
    │   ├── listener/             # StartupCheckListener（启动自检）、ReminderSchedulerListener（到期扫描定时任务）
    │   └── web/                  # BaseServlet 与各 Servlet（登录、设备、台账、用户、申请、撤回、审批、提醒、统计报表、日志、健康检查）
    ├── resources/
    │   └── build.properties      # Maven 过滤生成构建时间戳
    └── webapp/
        ├── css/style.css
        ├── index.jsp
        └── WEB-INF/
            ├── web.xml
            └── views/            # login / equipment-list / equipment-manage / borrow-list / user-manage / log-list / stats / error + nav.jspf
```

## 4. 快速开始

环境要求：**JDK 8、Maven 3.8+、Tomcat 9.x（不可 10+）、MySQL 8.0**。

1. 初始化数据库：

```bash
mysql -uroot -p --default-character-set=utf8mb4 < db/01-schema.sql
mysql -uroot -p --default-character-set=utf8mb4 < db/02-data.sql
```

> 答辩/录屏演示：如需打开网站即看到一条逾期记录，再执行 `mysql -uroot -p --default-character-set=utf8mb4 < db/03-demo-overdue.sql`（仅演示预置，不属于测试基线）。

2. 配置数据库连接（`conf/lab.properties` 已被 `.gitignore` 排除）：

```bash
cp conf/lab.properties.example conf/lab.properties
# 编辑 conf/lab.properties，填入真实口令
```

3. 构建 WAR：

```bash
mvn clean package
```

4. 部署到 Tomcat 9 并注入配置（推荐绝对路径）：

```bash
# Tomcat 的 bin/setenv.sh（Linux）或 bin/setenv.bat（Windows）
-Dlab.db.config=/abs/path/to/conf/lab.properties
```

5. 启动并访问 `http://127.0.0.1:8080/lab-equipment-borrowing-system/login`，访问 `/health` 应返回 `status=UP`、`database=UP`。

### 在 IntelliJ IDEA 中运行（Smart Tomcat）

1. 用 IDEA 打开仓库根目录，等待 Maven 自动导入（Project SDK 选 JDK 1.8）。
2. 确认已安装插件 **Smart Tomcat**（Settings → Plugins，Marketplace 搜索安装）。
3. 新建运行配置（Run → Edit Configurations → + → Smart Tomcat；本地 `.run/` 配置已被 `.gitignore` 排除，可按下面参数手动新建）：
   - Tomcat server：本机 Tomcat 9（例如 `E:/apache-tomcat-9.0.118`）
   - Deployment directory：`src/main/webapp`
   - Context path：`/lab-equipment-borrowing-system`
   - Server port：`8080`；Use classpath of module：`lab-equipment-borrowing-system`
   - VM options：`-Dfile.encoding=UTF-8 -Dlab.db.config=<仓库绝对路径>/conf/lab.properties`
4. 确认 MySQL 已启动、已执行上面第 1、2 步，点击 Run，访问 `http://127.0.0.1:8080/lab-equipment-borrowing-system/login`。
   - 注意：若 Tomcat 的 `bin/setenv.bat` 里写过旧的 `-Dlab.db.config`，会覆盖运行配置，需改为本项目的 `conf/lab.properties` 或删除该行。

Docker 方式（`cp .env.example .env` 后 `docker compose up -d --build`）及完整故障排查见 [DEPLOY.md](DEPLOY.md)。

### 演示账号

| 用户名 | 密码 | 角色 |
|---|---|---|
| `student` | `123456` | 学生 |
| `teacher` | `123456` | 教师 |
| `admin` | `admin123` | 管理员 |
| `liucy` | `123456` | 学生（多申请人、重叠与并发演示备用） |

> 以上为课程演示用预置账号，仅用于本地与答辩演示环境；真实部署应修改口令（见《安全自查表》`docs/测试/安全自查表-v0.5.md`）。

**中期演示脚本**：设备状态转换（重点 `LOW_STOCK` 阈值触发）、申请撤回与重叠校验（含并发）、逾期自动标记与提醒三组演示的逐条步骤、预期页面/数据库结果见《测试用例集》v0.5 第 16 节（`docs/测试/测试用例集-v0.5.md`，DEMO-ST / DEMO-WD / DEMO-OV / DEMO-OD 共 20 条）。

**FR-21 到期提醒演示提示**：用 `student` 借一台设备，`teacher` 批准并「确认借出」后，把该申请在 `tb_borrow_request` 中的 `expected_return_date` 改为明天（2 天内）即会在下次扫描时生成到期提醒；改为昨天（同时把 `expected_borrow_date` 改到更早）后，用 `admin`/`teacher` 在「借用申请」页点「立即执行到期扫描」（或等定时任务 / 重启应用），即可看到「已逾期」红色标记、逾期天数、站内提醒与「已逾期」筛选；逾期申请仍可点「归还入库」。

**FR-24 统计报表演示提示**：用 `teacher` 或 `admin` 登录后点顶部导航「统计报表」（`/stats`），默认展示全部时间的汇总指标卡、按设备类别/按存放实验室两张维度表与热门设备 Top 5（含 CSS 条形占比）；在页面顶部填写起止日期可筛选区间（留空表示不限），或把「热门设备」切换为 Top 10 / 20 后点「查询」。演示前可先按 FR-21 提示准备几笔不同状态的申请（待审批、已批准未借出、借用中、已逾期、已归还），即可直观看到「只有已确认借出的申请计入借用次数」。用 `student` 登录时导航不显示入口，直接访问 `/stats` 会提示「只有管理员或教师可以查看统计报表」。

**安全加固演示提示**：登录后查看任意表单源码，可见隐藏字段 `<input type="hidden" name="csrfToken" value="…">`，不同会话的值互不相同；用 `curl` 不带 `csrfToken`（或带其他会话取到的值）直接 POST `/approval`、`/equipment/admin`、`/borrow/apply` 等任一接口，会返回 403 与「表单校验失败：安全令牌缺失或已过期，请返回上一页刷新后重试」，数据库不产生任何变化；正常通过页面表单操作则不受影响。登录时故意输错口令，页面仍带有效令牌，直接改对后再次登录即可成功（无需刷新）。

## 5. 文档与过程记录

| 文档 | 位置 | 对应节点 |
|---|---|---|
| 需求规格说明书 | `docs/需求/` | 节点二（v0.1-需求冻结） |
| 架构设计说明书 / 数据库设计说明书 / 接口清单 | `docs/设计/` | 节点三（v0.2-架构评审） |
| 测试用例集 / 测试报告 / 缺陷与回归记录 / 安全自查表 | `docs/测试/` | 节点五（v0.5，2026-12-28 交付） |
| 答辩 PPT（22 页）/ 演示脚本 / 问答手册 / AI 使用说明 | `docs/答辩/` | 节点六（v1.0） |
| AI 协作记录 | `AI_LOG.md` | 全程 |
| 部署手册 | `DEPLOY.md` | 节点五、节点六 |

## 6. 分支与提交规范

- 分支：`main`（可运行主干，只接受验收通过的合并）← `dev`（集成分支）← `feature/xxx`（功能分支）。
- 提交信息：`类型(范围): 说明`，类型取 `feat` / `fix` / `refactor` / `docs` / `test` / `chore`；说明写清做了什么、为什么。
- 类型区分：功能/缺陷修复用 `feat(范围)` / `fix(范围)`（如 `feat(borrow): 实现申请撤回（FR-14、BR-05）`），文档同步用 `docs(范围)`（如 `docs(design): …`），测试文档用 `docs(test): …`；禁止 `fix bug`、`update`、`修改` 等模糊描述。
- 关联编号：涉及功能或业务规则的提交在说明中注明需求/规则编号（如 `FR-21`、`BR-07`、`TD-06`），缺陷修复注明 `BUG-xx`，便于与需求、测试用例和缺陷记录互相追溯。
- 大小限制：单次提交 ≤ 400 行、≤ 15 个文件；大改动拆分为可独立构建的小提交。
- 版本标签：`v0.1`（需求冻结）、`v0.2`（架构评审通过）、`v0.3`（中期一）、`v0.5`（中期二）、`v1.0`（答辩版本）。

## 7. AI 工具使用声明

本项目在开发与文档编写过程中使用了 AI 工具辅助，全部使用情况按时间顺序记录在 [AI_LOG.md](AI_LOG.md) 中，包括工具名称、用途、提示要点、产出摘要与采纳修改情况。所有 AI 产出均经本人核对、修改后提交，本人对仓库内全部代码与文档负责，并可在答辩中解释每一项设计与实现取舍。
