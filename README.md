# 校园实验室智排系统

校园实验室智排系统把实验目的、实验室设备和预约时段放在同一条业务链中。用户登录后描述实验任务，系统按设备标签、关键词匹配度和时段可用性排序，再在提交时检查实验室冲突、个人日程冲突和开放时间。

## 作品信息

- 作者：张驰（学号 241411040105）
- Git 仓库：https://github.com/shangsui/241411040105-
- 申报轨道：轨道 B，AI 辅助开发
- 后端：JDK 17、Spring Boot 3.3.5、Spring MVC、MyBatis 3.0.3
- 数据库：MySQL 8.0+
- 前端：原生 HTML、CSS、JavaScript

## 已实现功能

- 登录会话和退出登录
- 工作台统计，数据来自 /api/dashboard
- 未来 7 天预约量图表
- 实验目的驱动的实验室推荐
- 结合专业方向、历史使用偏好与近 7 天负载的个性化排序，展示命中关键词与推荐理由
- 推荐理由和时段可用性展示
- 实验室时段冲突、个人预约冲突和开放时间校验
- 冲突尝试记录为 REJECTED，便于查看和答辩演示
- 工作台展示累计冲突拦截次数
- 提交冲突后自动重新推荐当前可用实验室与时段
- 我的预约支持服务端分页、状态页签（全部/即将开始/已结束）、用途与实验室关键词搜索、取消、状态反馈和一键再次预约
- 按周浏览全校已确认预约的日程视图，支持上一周/下一周切换
- 学生预约进入待审批，教师在审批中心通过或驳回，通过前再次校验冲突
- 站内通知中心：审批结果、冲突拦截、开始前提醒和待办申请实时落库，支持未读角标与全部已读
- 签到与信用约束：开始前 15 分钟内可签到，结束仍未签到由定时任务标记爽约（NO_SHOW）；学生累计爽约达到 3 次后暂停新建预约，教师与管理员不受限
- 开始前提醒：定时任务每 10 分钟扫描未来 60 分钟内开始且未提醒的已确认预约，幂等写入站内通知
- 按学生/教师角色控制导航与审批接口权限
- 业务数据助手：可查询本人即将开始的预约、审批进度与开放实验室，解答审批、通知、冲突和取消规则；支持“明天下午 3 点到 5 点在 A-203 做目标检测采集”这类自然语言生成预约草稿，一键回填预约页（不直接落库，需本人确认提交），槽位不全时返回澄清追问
- 密码使用 BCrypt 加密存储；首次启动自动把历史明文密码升级为哈希，登录同时兼容哈希校验与明文即时升级
- MySQL 外键、索引和初始化数据

## 目录

智能实验室智排系统/
├─ pom.xml
├─ README.md
├─ sql/
│  ├─ schema.sql                  全新建库脚本（含签到、提醒字段）
│  ├─ data.sql                    演示账号与业务数据（密码为 BCrypt）
│  ├─ migration_v2_approval.sql   审批与通知表增量迁移（幂等）
│  └─ migration_v3_checkin_reminder.sql  签到时间、提醒标记与爽约索引（幂等）
├─ src/main/java/cn/campus/smartlab/
│  ├─ config/           Web MVC、密码加密与启动升级配置
│  ├─ controller/       REST 接口
│  ├─ service/          推荐、预约和业务规则
│  ├─ mapper/           MyBatis 数据访问
│  ├─ entity/           数据实体
│  ├─ dto/              请求对象
│  └─ exception/        登录拦截和统一异常
├─ src/main/resources/
│  ├─ application.yml
│  └─ static/           登录页和单页业务界面
└─ docs/
   ├─ 代码说明文档.md
   └─ screenshots/

## 本地运行

1. 安装 JDK 17、Maven 3.9+ 和 MySQL 8.0+。
2. 全新数据库：依次执行 sql/schema.sql 和 sql/data.sql（会重建并清空 smart_lab_scheduler 库，仅用于初始化）。已有数据库升级：按版本顺序执行 sql/migration_v2_approval.sql、sql/migration_v3_checkin_reminder.sql，两个迁移均为幂等脚本，可重复执行。
3. 按需修改 src/main/resources/application.yml，也可以设置 DB_HOST、DB_PORT、DB_NAME、DB_USERNAME 和 DB_PASSWORD。
4. 在项目根目录执行 `mvn clean package -DskipTests`，再执行 `java -jar target/smart-lab-scheduler-1.0.0.jar`（路径含中文时推荐此方式；不建议在中文路径下使用 mvn spring-boot:run）。
5. 打开 http://localhost:8080。

演示账号：学生 `20240101` / `123456`，教师 `teacher01` / `123456`。学生提交的预约需教师在审批中心处理；教师本人提交自动确认。初始化脚本中的密码已是 BCrypt 哈希；若使用更早版本的明文数据，首次启动会自动升级。

## 预约状态与定时规则

- 状态流转：学生提交为 PENDING，教师通过后为 CONFIRMED，驳回或冲突拦截为 REJECTED，本人取消为 CANCELLED，结束未签到由定时任务标记为 NO_SHOW；教师本人提交直接 CONFIRMED。
- 签到窗口：预约开始前 `app.booking.check-in-early-minutes`（默认 15）分钟至预约结束时间，仅预约本人可签到，签到时间写入 check_in_time。
- 爽约限制：学生累计 NO_SHOW 达到 `app.booking.no-show-limit`（默认 3）次后，新建预约会被拒绝并提示联系教师；教师和管理员不受该限制。
- 开始前提醒：定时任务 cron 为 `0 */10 * * * ?`（每 10 分钟），扫描开始时间在未来 60 分钟内、remind_sent=0 的 CONFIRMED 预约，写入 BOOKING_REMINDER 通知并置 remind_sent=1；同一预约只提醒一次。
- 定时维护同时把当天已过结束时间、仍无签到记录的 CONFIRMED 预约标记为 NO_SHOW；历史数据可通过迁移脚本补写 check_in_time，避免升级后被误判。

## 接口

| 方法 | 接口 | 用途 |
| --- | --- | --- |
| POST | /api/auth/login | 登录并建立会话 |
| GET | /api/auth/me | 获取当前登录状态 |
| POST | /api/auth/logout | 退出登录 |
| GET | /api/dashboard | 工作台统计 |
| GET | /api/labs | 获取开放实验室 |
| GET | /api/bookings | 获取当前用户全部预约（工作台、助手、再次预约使用） |
| GET | /api/bookings/page | 分页查询本人预约，参数 page/size/status/scope/keyword，返回 records/total/page/size/pages |
| GET | /api/bookings/calendar | 按日期或 start/end 区间获取已确认预约 |
| POST | /api/recommendations | 获取实验室推荐 |
| POST | /api/bookings | 创建预约并校验冲突、爽约次数与开放时间 |
| POST | /api/bookings/{id}/check-in | 在签到窗口内为本人预约签到 |
| DELETE | /api/bookings/{id} | 取消当前用户预约 |
| GET | /api/approvals | 教师按状态查看预约申请 |
| GET | /api/approvals/pending-count | 待审批数量 |
| POST | /api/approvals/{id}/approve | 教师通过申请（二次冲突校验） |
| POST | /api/approvals/{id}/reject | 教师驳回申请并填写原因 |
| GET | /api/notifications | 当前用户通知列表 |
| GET | /api/notifications/unread-count | 未读通知数量 |
| POST | /api/notifications/{id}/read | 标记单条通知已读 |
| POST | /api/notifications/read-all | 全部通知标记已读 |
| POST | /api/assistant/query | 业务助手：查询数据、解答规则或生成预约草稿；返回 answer/intent，草稿意图额外返回 draft（日期、起止时间、labId、用途及缺失槽位） |

预约和推荐接口要求先登录。用户编号由服务端会话读取，客户端不能通过请求体伪造预约归属。

## 智能推荐规则

LabMatchService 将实验目的与实验室方向标签对应。机器视觉方向识别图像、相机、目标检测和采集等信号，硬件开发方向识别嵌入式、电路、焊接和示波器等信号，数据计算方向识别数据、论文、模型和分析等信号，机器人方向识别机械臂、激光雷达、导航和控制等信号，并返回命中的关键词 matchedSignals。

RecommendationService 在标签匹配分基础上叠加三类个性化信号：与学生专业相关的方向加分、按历史有效预约统计的常用方向加分、近 7 天实验室负载较弱时的少量加分；最终分限制在 98 分以内，并把专业、历史偏好和负载情况写入推荐理由。推荐结果同时检查实验室和个人时段是否可用。

AssistantService 采用可解释的本地意图识别，不依赖外部大模型：对“我的预约/审批进度/空闲实验室”等问题直接读取当前登录用户的真实数据（自动过滤已结束预约），对取消、开放时间、冲突、审批和通知等问题返回对应规则。预约代办会解析相对日期（今天/明天/后天/周几/M月d日）、时段（区间、单点默认 2 小时、上午/下午/晚上默认段、12 小时制）、实验室（房号归一化、全名与方向关键词）和用途，信息齐全时返回 BOOKING_DRAFT 草稿，缺少槽位时返回 BOOKING_CLARIFY 并列出缺失项；草稿只用于前端回填，不会绕过确认直接写库。intent 字段用于前端区分查询、规则、草稿与澄清等响应类型。

## 构建验证

执行 mvn test。当前项目没有额外的自动化测试类，mvn test 已完成编译并通过。
