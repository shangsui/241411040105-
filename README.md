# 校园实验室智排系统

## 项目定位

校园实验室预约常见的问题是“看得到房间，看不懂是否适合”。本项目把预约、冲突检测和实验室匹配放在同一条业务链中。用户填写实验目的后，系统根据实验室设备标签、实验目的关键词、容量和可用时段生成排序结果，预约提交时再次校验冲突。

申报轨道：**轨道 B，AI 辅助开发**。智能模块采用可解释的规则评分，便于答辩时说明输入、决策和输出。

## 功能清单

- 工作台：近期预约、未来 7 天使用量、需要关注的低匹配预约
- 智能预约：实验目的输入、实验室推荐、匹配度与推荐理由
- 冲突检测：实验室时段冲突、同一用户时间冲突、开放时间校验
- 我的预约：查看、取消、状态反馈
- 业务规则助手：解释开放时间、预约规则和推荐逻辑
- MySQL 持久化：用户、实验室、预约三张核心表，含外键和索引

## 技术栈与目录

- 后端：JDK 17、Spring Boot 3.3.5、Spring MVC、MyBatis 3.0.3、MySQL 8.0+
- 前端：原生 HTML + CSS + JavaScript，直接调用 `/api` 接口
- 目录：`src/main/java` 按 Controller、Service、Mapper、Entity、DTO 分层，`src/main/resources/static` 为前端页面，`sql` 为数据库脚本

## 运行步骤

1. 安装 JDK 17、Maven 3.9+、MySQL 8.0+。
2. 在 MySQL 客户端执行 `sql/schema.sql`，再执行 `sql/data.sql`。
3. 修改 `src/main/resources/application.yml` 中的数据库用户名和密码，或设置 `DB_HOST`、`DB_PORT`、`DB_NAME`、`DB_USERNAME`、`DB_PASSWORD` 环境变量。
4. 在项目根目录执行 `mvn spring-boot:run`。
5. 浏览器访问 `http://localhost:8080`。演示账号为 `20240101 / 123456`。

## 接口摘要

| 方法 | 接口 | 用途 |
| --- | --- | --- |
| GET | `/api/dashboard` | 工作台统计 |
| GET | `/api/labs` | 获取开放实验室 |
| GET | `/api/bookings?userId=1` | 获取我的预约 |
| POST | `/api/recommendations` | 获取智能推荐 |
| POST | `/api/bookings` | 创建预约并校验冲突 |
| DELETE | `/api/bookings/{id}?userId=1` | 取消预约 |
| POST | `/api/assistant/query` | 业务规则问答 |

## 核心设计说明

智能推荐不是独立聊天窗口。推荐请求携带实验目的、日期和时间偏好，服务层遍历开放实验室并依据“设备标签 + 实验目的关键词 + 使用场景”计算分数，同时返回可读的推荐理由。创建预约时，服务层使用数据库条件查询检查实验室和用户两个维度的时间重叠，任何一项冲突都会返回明确错误信息。

## 截图与 Git

文档应放入系统真实运行截图，建议至少包含工作台、智能推荐、预约成功后的我的预约三个页面。建议保留以下连续提交记录：

```text
feat: 初始化 Spring Boot 与 MyBatis 工程
feat: 完成实验室和预约数据模型
feat: 增加冲突检测与智能推荐服务
feat: 完成工作台和预约交互页面
docs: 补充运行说明和功能截图
```
