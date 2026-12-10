# group-purchase-server

社区团购（生鲜自提）拼团系统 —— 服务端
《软件开发综合实训》期末考核项目（案例三）

## 技术栈

| 项 | 版本 |
| --- | --- |
| JDK | 17 |
| Spring Boot | 3.2.5（jakarta.*） |
| MyBatis | 3.0.3 + PageHelper 2.1.0 |
| MySQL | 8.0（utf8mb4 / InnoDB） |
| Redis | 7 |
| 认证 | Spring Security + JWT（jjwt 0.12.5） |
| 文档 | Knife4j 4.5.0（OpenAPI 3） |

## 环境要求

- JDK 17（本项目使用 `D:\app\jdk17\jdk-17.0.2`）
- Maven 3.6+
- MySQL 8.0
- Redis 7

## 启动步骤

1. 初始化数据库（会先 DROP 再建库，注意不要在生产库执行）：

   ```
   mysql -uroot -p < src/main/resources/db/schema.sql
   mysql -uroot -p < src/main/resources/db/data.sql
   ```

2. 启动 Redis（本机未安装时用 Docker）：

   ```
   docker run -d --name gb-redis -p 6379:6379 redis:7
   ```

3. 启动应用（数据库密码可用环境变量覆盖）：

   ```
   set MYSQL_PASSWORD=你的密码
   mvn spring-boot:run
   ```

4. 打开接口文档：http://localhost:8080/doc.html

## 演示账号

| 用户名 | 密码 | 角色 |
| --- | --- | --- |
| admin | 123456 | 平台管理员 |
| leader01 / leader02 | 123456 | 团长 |
| user03 ~ user29 | 123456 | 居民 |

## 模块说明

- `common`：统一响应体、全局异常、分页结构
- `config`：Security、Redis、OpenAPI 配置
- `security`：JWT 签发/解析、认证过滤器
- `entity / dto / vo`：实体、入参、出参
- `mapper`：MyBatis 接口与 XML（动态 SQL 在 `resources/mapper/GroupActivityMapper.xml`）
- `service`：业务逻辑
- `controller`：接口层，不写业务逻辑

## 已知问题

- 下单、支付回调、核销、统计导出尚未实现（第 16 周开发）
- prod 环境的数据库与 JWT 密钥必须通过环境变量注入，不能使用 dev 默认值
