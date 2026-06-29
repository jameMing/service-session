# service-session-spring-boot-starter

基于 **Spring Boot 2.7** 的通用 **JWT Access + Redis 不透明 Refresh + 滑动 `session:idle`** 会话能力，以 **Maven Starter** 形式供多个后端应用复用。

> **说明**：本模块解决的是 **无状态 API 的双令牌与 Redis 侧会话控制**，与 **`spring-boot-starter-session`（Spring Session，复制 HttpSession 到 Redis）** 是不同概念。若同时使用，需自行理清 HttpSession 与 JWT 的职责边界，避免两套会话语义冲突。

---

## 功能与设计

### 目标

- **Access JWT（短效）**：每次请求通过 `Authorization: Bearer` 携带；过期后由客户端用 Refresh 换新，而不是把业务会话寿命绑死在 JWT 的 `exp` 上。
- **Refresh 不透明串（与 idle 同周期）**：仅用于专用刷新接口；存 Redis，支持轮换。
- **滑动空闲 `session:idle:{userId}`**：任意一次「带合法 Access 且通过 Redis + 用户加载」的请求会续期该键；超过 `session-idle-minutes` 无此类请求则键过期，**即使用户仍持有 Refresh 也应拒绝刷新**（与常见安全模型一致）。
- **强制下线**：删除 `session:idle` 与用户当前 refresh 绑定（见下文 Redis 键）。

### 组件分工

| 组件 | 职责 |
|------|------|
| `JwtTokenProvider` | HS256 签发 / 解析 Access JWT（`sub` = 用户 ID，`username` claim）。 |
| `JwtAuthenticationFilter` | 解析 Bearer、校验 idle 存在、滑动续期 idle、加载 `UserDetails`、写入 `SecurityContext` 与 `LoginUserHolder`。 |
| `JsonAuthenticationEntryPoint` | 未认证时写 JSON；若仅 Access 过期则 **HTTP 419**（可配置），便于前端与「未登录 401」区分。 |
| `SessionTokenRedisService` | refresh 轮换、`bindSlidingSession`、`revokeRefreshOnly`、`clearServerSession` 等 Redis 操作。 |
| `SessionUserLoader` | **由宿主实现**：根据用户 ID 加载 `UserDetails`（权限、用户名等来自宿主域模型）。 |

### Redis 键约定

定义见 [`SessionRedisKeys`](src/main/java/com/service/session/SessionRedisKeys.java)：

| 键模式 | 含义 |
|--------|------|
| `session:idle:{userId}` | 滑动会话；值可为上次活跃时间戳；TTL = `sessionIdleMinutes`。 |
| `refresh:{opaque}` | 不透明 refresh → 值为 `userId` 字符串；TTL 与 idle 对齐。 |
| `session:refresh:{userId}` | 当前用户生效的 opaque；用于校验轮换与踢人时 O(1) 找到对端 refresh 键。 |

### 自动配置

入口：[`META-INF/spring.factories`](src/main/resources/META-INF/spring.factories) → [`SessionSecurityAutoConfiguration`](src/main/java/com/service/session/autoconfigure/SessionSecurityAutoConfiguration.java)。

- **`JwtTokenProvider`**：始终注册（需能绑定 `SessionJwtProperties`）。
- **`SessionTokenRedisService`**：当存在 **`StringRedisTemplate`** Bean 时注册。
- **`JwtAuthenticationFilter`**：当存在 **`StringRedisTemplate`**、**`SessionUserLoader`**、**`JwtTokenProvider`** 时注册。
- **`JsonAuthenticationEntryPoint`**：注册；依赖容器中的 **`ObjectMapper`**（通常由 `spring-boot-starter-json` / Web 场景提供）。

**本模块不注册完整的 `SecurityFilterChain`**：放行路径、Swagger、方法级权限等由宿主应用自行配置，仅向宿主暴露上述 Bean。

---

## Maven 坐标与安装

```xml
<dependency>
    <groupId>com.service.session</groupId>
    <artifactId>service-session-spring-boot-starter</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

在本仓库根目录执行：

```bash
mvn clean install
```

将 JAR 安装到本地仓库；生产环境建议 **`mvn deploy`** 到公司私服并固定版本号。

**版本约束**：当前 Parent 为 **Spring Boot 2.7.18**、**JDK 8**。宿主应用宜使用相同 Boot 主版本，避免 `javax.*` / `jakarta.*` 与安全链 API 不兼容。

---

## 配置项（`spring.application.jwt`）

由 [`SessionJwtProperties`](src/main/java/com/service/session/props/SessionJwtProperties.java) 绑定，前缀：**`spring.application.jwt`**。

| 属性 | 说明 | 默认 |
|------|------|------|
| `secret` | HS256 密钥（生产务必使用长随机串；可通过环境变量注入） | `change-me` |
| `access-expire-minutes` | Access JWT 有效分钟数 | `10` |
| `session-idle-minutes` | 滑动空闲与 Redis 中 refresh/idle 的 TTL（分钟） | `30` |
| `expire-minutes` | **兼容项**：若仍配置，会映射到 `session-idle-minutes` | — |
| `api-json-uri-prefix` | 仅当请求 URI 以此开头时，未认证响应写统一 JSON | `/api/v1/` |
| `access-token-expired-http-status` | Access 仅过期时的 HTTP 状态码 | `419` |
| `access-expired-json-message` | 上述场景 JSON 中的 `msg` | `访问令牌已过期` |
| `unauthorized-json-message` | 普通未认证（401）JSON 中的 `msg` | `认证失败1` |

示例（`application.properties`）：

```properties
spring.application.jwt.secret=${YOUR_JWT_SECRET:please-change-min-32-chars-for-hs256}
spring.application.jwt.access-expire-minutes=10
spring.application.jwt.session-idle-minutes=30
```

同时需配置 **Spring Data Redis**（如 `spring.redis.host` 等），保证存在 **`StringRedisTemplate`**。

---

## 新应用接入步骤

### 1. 依赖与环境

- 引入上述 **`service-session-spring-boot-starter`**。
- 引入 **`spring-boot-starter-web`**（或至少能提供 **`ObjectMapper`**、Servlet 环境的组合）、**`spring-boot-starter-security`**、**`spring-boot-starter-data-redis`**。
- 配置 Redis 与 `spring.application.jwt.*`。

### 2. 实现 `SessionUserLoader`

实现接口 **`com.service.session.security.SessionUserLoader`**，并注册为 Spring Bean：

```java
UserDetails loadByUserId(long userId);
```

从宿主的用户/权限存储组装 **`UserDetails`**（含 `getAuthorities()`）。若用户不存在可返回 `null`，过滤器将拒绝认证。

### 3. 配置 `SecurityFilterChain`

在宿主 `@Configuration` + `@EnableWebSecurity` 中：

- `sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS)`。
- 对 **登录、验证码、refresh** 等路径 **`permitAll`**；其余按业务 **`authenticated()`** 或细粒度授权。
- `addFilterBefore(**jwtAuthenticationFilter**, UsernamePasswordAuthenticationFilter.class)`（注入本模块提供的 **`JwtAuthenticationFilter`**）。
- `exceptionHandling().authenticationEntryPoint(**jsonAuthenticationEntryPoint**)`（注入 **`JsonAuthenticationEntryPoint`**）。

路径与文档白名单完全由宿主维护。

### 4. 登录成功后的令牌签发（宿主业务）

本模块**不负责**校验用户名密码或验证码。校验通过后建议顺序：

1. `sessionTokenRedisService.revokeRefreshOnly(userId)`（顶掉同用户旧 refresh，推荐）。
2. `String opaque = sessionTokenRedisService.newRefreshOpaque()`。
3. `sessionTokenRedisService.bindSlidingSession(userId, opaque)`。
4. `String access = jwtTokenProvider.createAccessToken(userId, username)`。
5. 将 **access** 与 **opaque** 返回客户端（字段名自行约定，例如 `token` + `refreshToken`）。

注入 **`SessionTokenRedisService`**、**`JwtTokenProvider`**。

### 5. Refresh 接口（宿主业务）

1. 读取客户端提交的 **refreshToken**。
2. 调用 **`sessionTokenRedisService.rotateRefresh(refreshToken)`**，得到 **`RefreshRotationResult`**（`userId` + 新的 `refreshToken`）。
3. 宿主再查用户表，组装业务字段；调用 **`jwtTokenProvider.createAccessToken(userId, username)`** 得到新 Access 并返回。

若抛出 **`SessionAuthException`**，根据 **`SessionAuthFailure`**（空白、无效、不一致、idle 已失效等）映射为统一业务异常或 HTTP 401 文案。

### 6. 踢人 / 强制下线

调用 **`sessionTokenRedisService.clearServerSession(userId)`**。若宿主另有「在线人数」等计数，应在确认 **曾存在 `session:idle`** 后再递减，避免误减。

### 7. 业务代码获取当前用户 ID

使用 **`com.service.session.security.LoginUserHolder`**：

- `getUserIdOrNull()` / `requireUserId()`  

仅在 **JWT 过滤器之后**、**同一请求线程**内有效。

---

## 客户端约定

- 调用受保护接口：请求头 **`Authorization: Bearer <accessToken>`**。
- Access 过期：服务端对匹配 `api-json-uri-prefix` 的请求返回 **419**（默认）及 JSON（含 `code`、`msg`、`timestamp`）；客户端应 **调 refresh 换新令牌后重试**，勿与未登录 **401** 混处理。

---

## 与 Spring Session 的区别（再次强调）

| 维度 | 本 starter | `spring-boot-starter-session` |
|------|------------|-------------------------------|
| 会话载体 | Access JWT + Redis refresh + idle | 主要为 **HttpSession** 外置 |
| API 形态 | 典型前后端分离、Bearer Token | 浏览器 Cookie、Session ID |
| 适用 | 多端统一 Token、无状态网关 | 传统服务端渲染、Session 亲和 |

---

## 开发与本仓库构建

```bash
mvn clean test   # 含 starter 内单测
mvn clean install
```

---

## 注意事项

1. **多系统共用一个 Redis 实例**时，当前键前缀为固定字符串；若需隔离，应在后续版本考虑可配置 **全局 key 前缀**，或划分 Redis DB / 独立实例。
2. **密钥**：`secret` 过短时实现内会按 HS256 建议做填充，生产仍应使用 **足够长的随机密钥**。
3. **排除自动配置**：若某环境不需要 JWT 链，可通过 Spring Boot 的 `exclude` 排除 `SessionSecurityAutoConfiguration`，并避免定义 `SessionUserLoader`（则不会注册 `JwtAuthenticationFilter`）。

---

## 参考宿主工程

与 `service-session` 同工作区联调的示例后端：`e:\workspace\kaoshi\secure-exam-backend`（`SessionUserLoader` 桥接、`SecurityFilterChain`、登录与 refresh 中对 `SessionTokenRedisService` / `JwtTokenProvider` 的调用）。
