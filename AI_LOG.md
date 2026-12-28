# AI 协作记录（AI_LOG）

本文件按时间顺序记录本项目开发与文档编写过程中使用 AI 工具的情况，供课程设计过程评审与答辩质询核对。

**记录要素**：时间、工具、用途、提示要点、产出摘要、采纳与修改情况。

**填写规则**

- 仅记录真实发生的使用，不补记、不虚构；未使用 AI 的提交不写。
- 每次使用至少一条，与对应提交（commit）或文档版本对应。
- 「提示要点」写清楚向 AI 要了什么、给了哪些上下文，不必粘贴全文；「采纳与修改情况」如实写采纳了多少、改了什么、为什么改。
- 风险等级参考：L1 代码补全/语法查询/报错解释/注释润色 → 本表可简记；L2 架构比选/需求拆解/设计草案/核心业务规则生成/重构方案 → 必须逐条记录；L3 整包代写、伪造运行结果等禁止，不在本表记录范围。

> 说明：本表自课程设计仓库规范化之日起记录。此前的实验阶段若不在此仓库内，请另行按实际情况说明；若曾使用 AI 工具，请如实补录于本表起始位置。

---

## 记录列表

| 序号 | 时间 | 工具 | 用途（对应任务） | 提示要点 | 产出摘要 | 采纳与修改情况 |
|---|---|---|---|---|---|---|
| 1 | 2026-12-28 | WorkBuddy（AI 编程助手） | 需求规格说明书 v0.1 起草（L2：需求拆解、用例补全、功能/非功能清单） | 基于既有代码、建库脚本与课程设计要求，起草需求规格说明书 v0.1：业务背景、角色、用例图与用例描述、功能需求清单（标优先级与实现状态）、业务规则、非功能需求、数据概念模型、验收标准、待确认事项 | 产出 `docs/需求/需求规格说明书-v0.1.md`（含 26 条功能需求、12 条业务规则、9 条非功能需求、8 条验收标准与实现对照附录） | 待本人逐条核对：题目卡验收要点、必备/扩展功能取舍与待确认事项（Q-01 ~ Q-05）需本人确认后定稿 |
| 2 | 2026-12-28 | WorkBuddy（AI 编程助手） | 架构设计说明书 v0.2 起草（L2：架构方案、ADR 取舍、扩展性与技术债务梳理） | 基于需求规格说明书 v0.1 与既有代码，起草架构设计说明书：架构风格、分层与模块、9 条 ADR、部署视图、非功能设计对照、已知技术债务与 v1.0 路线图 | 产出 `docs/设计/架构设计说明书-v0.2.md` | 待本人核对：ADR 理由与自评结论需本人能口头复述；技术债务清单（TD-01 ~ TD-10）已如实列出待整改项 |
| 3 | 2026-12-28 | WorkBuddy（AI 编程助手） | 数据库设计说明书 v0.2 起草（L2：数据库设计草案、索引与查询匹配分析） | 基于 `db/01-schema.sql` 与 DAO SQL，起草数据库设计说明书：ER 图、4 张表结构、数据字典、事务与并发、索引与查询匹配、演进预案 | 产出 `docs/设计/数据库设计说明书-v0.2.md`；发现并记录 `applicant_id` 缺索引、设备模糊检索无法走索引等缺口 | 待本人核对：建库后需用 `SHOW INDEX` / `EXPLAIN` 实测验证索引分析结论 |
| 4 | 2026-12-28 | WorkBuddy（AI 编程助手） | 接口清单 v0.2 起草（L1/L2：依据代码整理路由、参数、错误与权限） | 基于 `web.xml`、各 Servlet 与 Service 异常消息，整理 8 个路由（含 GET/POST）的请求参数、响应、错误消息、权限与需求对照 | 产出 `docs/设计/接口清单-v0.2.md` | 待本人核对：建议逐条对照代码抽查，确认错误消息摘录与代码一致 |
| 5 | 2026-12-28 | WorkBuddy（AI 编程助手） | 代码实现 v1.0 必备功能（L2：核心业务规则生成、跨层改动） | 在既有 Servlet/JSP/JDBC 架构上补齐 FR-04 用户管理、FR-07 ~ FR-09 设备台账管理、FR-23 日志查询页；顺带修复 JSP 输出转义（TD-01）与驳回理由输入框（TD-07） | 新增 `PageResult`、`EquipmentService`、`UserService`、`LogService`、5 个 Servlet、3 个 JSP、公共导航 `nav.jspf`；改动 `User`/`UserDAO`/`AuthService`、`EquipmentDAO`、`OperationLogDAO`、4 个既有 JSP、`web.xml`、`db/01-schema.sql`（`tb_user` 增加 `enabled`） | 待本人逐段走查并确认能讲清：占用 = 总库存 − 可借数量、版本号条件更新、日志日期左闭右开区间、停用/角色/最后管理员校验；已用 H2(MySQL 模式) 跑 39 项冒烟断言全部通过，MySQL 实库与 Tomcat 页面渲染需本人复跑 |
| 6 | 2026-12-28 | WorkBuddy（AI 编程助手） | 文档与代码同步（L1/L2：状态回填、接口与数据库文档同步） | 按新实现回填需求 FR 状态、接口清单新增 5 路由、数据库设计说明书补充 `tb_user.enabled`、架构文档更新技术债务状态 | 更新 `需求规格说明书-v0.1.md`、`接口清单-v0.2.md`（v0.2.1）、`数据库设计说明书-v0.2.md`（v0.2.1）、`架构设计说明书-v0.2.md`（v0.2.1）、`README.md` 实现状态表 | 待本人核对后再提交 |
| 7 | 2026-12-28 | WorkBuddy（AI 编程助手） | 运行期中文乱码排查与修复（L1/L2：截图定位、JSP 编码加固） | 用户反馈运行后网站乱码并给出截图：正文中文正常，仅顶部导航栏乱码；要求定位根因并修复 | 8 个 JSP 首行显式声明 `pageEncoding="UTF-8"`；公共片段 `nav.jspf` 第一行加 `<%@ page pageEncoding="UTF-8" %>`（静态包含片段此前未声明编码，被 Jasper 按默认 ISO-8859-1 读取）；`.idea/encodings.xml` 固定项目编码；`.gitignore` 增加 `.smarttomcat/`；本地重建部署回归 6 个页面导航与正文中文均正常 | 修复方案全部采纳；`.idea/encodings.xml` 仅本地生效不入库。`nav.jspf` 编码声明为乱码根因，前一轮只核对响应字节与主页面正文未覆盖片段，由用户截图后补充定位 |
| 8 | 2026-12-28 | WorkBuddy（AI 编程助手） | FR-05 登录失败锁定与口令加盐实现（L2：核心安全规则、跨层改动、数据库迁移与文档同步） | 按需求 FR-05 与架构 ADR-07 实施：`tb_user` 增加 `password_salt`/`failed_login_count`/`locked_until`；`PasswordDigest` 升级为 PBKDF2WithHmacSHA256（120000 次迭代、16 字节随机盐）并兼容旧无盐摘要登录后自动升级；`AuthService` 事务内行锁校验、连续失败 5 次锁定 10 分钟；新建/重置口令走加盐摘要；同步需求、数据库设计、接口清单、架构 ADR/债务、README | 修改 `PasswordDigest`、`AuthService`、`UserService`、`UserDAO`、`User`；更新 `db/01-schema.sql`、`db/02-data.sql`（Python 预生成 4 个演示账号加盐摘要）；同步需求规格说明书 v0.1.1、数据库设计说明书 v0.2.2、接口清单 v0.2.2、架构设计说明书 v0.2.2、`README.md` | 方案全部采纳。本地 MySQL 实测通过：旧摘要登录自动升级、连续 5 次失败锁定、锁定期正确口令拒绝、锁定过期后恢复计数、新建/重置口令加盐并解锁、停用提示、新演示数据 4 账号可登录；已重跑建库脚本恢复演示数据 |
| 9 | 2026-12-28 | WorkBuddy（AI 编程助手） | FR-14 申请撤回与 FR-15 重叠申请校验实现（L2：核心业务规则、并发控制、跨层改动、数据迁移与文档同步） | 按需求 FR-14/FR-15 实施：学生撤回本人 `PENDING` 申请（新增状态 `CANCELLED`、路由 `/borrow/cancel`）；同一申请人同设备有效申请时段重叠校验（闭区间，首尾同日算重叠）；考虑并发一致性（申请人行锁 + 锁定读）；同步需求、数据库设计、接口清单、架构文档与 README | 新增 `BorrowCancelServlet`；修改 `BorrowService`（`cancel`、`apply` 重叠校验、申请人行锁）、`BorrowRequestDAO`（`cancel`、`findOverlapping` 锁定读）、`UserDAO.lockById`、`RequestStatus`（`CANCELLED`）、`borrow-list.jsp`（撤回按钮 + confirm）、`web.xml`、`db/01-schema.sql`（status 注释 + `idx_borrow_applicant`）；同步需求规格说明书 v0.1.2、数据库设计说明书 v0.2.3、接口清单 v0.2.3、架构设计说明书 v0.2.3、`README.md` | 方案全部采纳。本地 MySQL + Tomcat 实测 39 项断言全部通过（撤回/越权/已批准不可撤回/重复撤回、重叠各状态与边界日期、并发同时提交两笔重叠申请仅一笔成功、主流程回归、/health）；已重跑建库脚本恢复演示数据 |
| 10 | 2026-12-28 | WorkBuddy（AI 编程助手） | FR-21 到期提醒与逾期标记实现（L2：扩展功能方案取舍、定时任务、并发幂等、跨层改动、数据迁移与文档同步） | 用户从候选方案中选择实现 FR-21（逾期提醒）。目标：借用到期前提醒、到期未还自动标记逾期并在列表突出显示、逾期记录可筛选、逾期数量/天数计算正确；要求延续既有「事务 + 条件更新 + 文档同步」风格，不引入调度框架与外部通知服务 | 新增 `ReminderService`（到期扫描：逾期标记 + 到期前 2 天提醒，事务 + 候选行锁定读 + 判重）、`ReminderSchedulerListener`（启动后约 5 秒首次、此后每 10 分钟；异常不终止线程）、`Notification`、`NotificationType`、`NotificationDAO`、`ReminderScanServlet`（`POST /reminder/scan` 教师/管理员手动触发）、`NotificationReadServlet`（`POST /notification/read` 单条/全部已读）；修改 `RequestStatus`（新增 `OVERDUE`）、`BorrowRequest`（逾期天数/剩余天数/即将到期派生）、`BorrowRequestDAO`（`markReturned` 支持 `OVERDUE`、`findOverlapping` 含 `OVERDUE`、`lockOverdue/markOverdue/lockDueSoon/countByStatus/countDueSoon`）、`BorrowService`（归还支持逾期并写逾期天数、自动已读提醒）、`BorrowListServlet`、`borrow-list.jsp`、`style.css`、`web.xml`、`StartupCheckListener`/`HealthServlet`（关键表增加 `tb_notification`）、`db/01-schema.sql`（新增 `tb_notification`、`status` 注释增加 `OVERDUE`）、`scripts/healthcheck.sh`；同步需求规格说明书 v0.1.3、数据库设计说明书 v0.2.4、接口清单 v0.2.4、架构设计说明书 v0.2.4（新增 ADR-10、TD-11）、`README.md`、`DEPLOY.md` | 方案全部采纳。关键取舍：用独立状态 `OVERDUE` 而非实时布尔位（可筛选、可审计、只标记一次）；站内提醒落表 `tb_notification`（`(request_id, type)` 唯一键判重、已读状态）；`OVERDUE` 仍可归还且归还/逾期时自动已读旧提醒。本地 MySQL 8.4 + Tomcat 9 实测两阶段共 87 项断言全部通过（到期前 0/1/2 天边界与 3 天不提醒、手动与重启后自动扫描、逾期 2/3 天计算、重复扫描不重复标记/日志/提醒、`OVERDUE` 筛选与红色行、统计口径按学生本人/教师全部隔离、逾期归还与库存恢复、提醒越权/非法参数/单条与全部已读、学生不能触发扫描、重叠/撤回/驳回/错误口令回归、`/health` 含新表）；已重跑建库脚本恢复演示数据。演示提示写入 README |
