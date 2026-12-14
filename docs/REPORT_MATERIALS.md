# 智联中转 AI API Hub · JavaWeb 实验报告素材

## 1. 实验目标与环境

实现一个统一模型入口，使调用方用同一种请求格式访问不同渠道，同时让管理员管理用户、渠道与额度。实验重点是 Spring MVC 分层、关系数据库、身份与权限控制、HTTP 流式传输和事务一致性。

|部分|本项目选择|
|---|---|
|系统与开发工具|Windows、IntelliJ IDEA、JDK 17、Maven 3.9.x|
|服务端|Spring Boot 3.5.7、Web MVC、Validation、Spring Data JPA、MySQL Connector/J、RestClient|
|安全|Spring Security Crypto BCrypt、OAuth2 JOSE 的 Nimbus JWT 编解码、JCA AES-GCM|
|页面|本地 Vue 3.5.22、原生模块、响应式 CSS、ECharts 5.6.0、自绘 SVG|
|数据|MySQL 8.x，InnoDB 与 utf8mb4。自动测试独立使用 H2 内存库|

### 复现实验

1. 启动 MySQL 服务。CMD 切换到项目根目录，执行 `mysql -u root -p < sql/init.sql`。PowerShell 使用 `mysql -u root -p --default-character-set=utf8mb4 -e "source sql/init.sql"`。检查 ai_api_hub 下的 8 张表。
2. IDEA 打开 pom.xml，导入 Maven，设置项目与 Maven 的 JDK 为 17。修改 src/main/resources/application.yml 中 datasource，或给运行配置设置 DB_USER 和 DB_PASSWORD。首次运行会在工作目录生成 .hub-master.key，也可预先设置 HUB_SECRET。保留同一工作目录与密钥。
3. 执行 `mvn test` 或 `.\mvnw.cmd test`。运行 HubApplication.main，访问 [本机门户](http://localhost:8080)。demo 用于普通用户实验，admin 用于管理员实验。公开仓库不分发登录密码，可按 [README 的账号说明](../README.md#2-演示账号) 注册并配置本地实验账号。
4. 创建一个仅允许 gpt-4o 的令牌，在调试台调用。对比日志、余额、令牌用量与仪表盘。记录请求编号，报告截图中遮盖所有密钥。

## 2. 需求与角色用例

|参与者|入口与行为|验证条件|
|---|---|---|
|访客|首页查看指标、能力与公告，模型广场按厂商、能力、可用性查看价格，接入文档复制代码，注册或登录|只能读取公开内容，不能调用管理接口|
|普通用户 USER|管理自己的令牌、白名单、有效期和限额，在线调试，查询用量、日志与流水，兑换额度、修改密码、退出|令牌和日志按用户隔离。停用后不能登录和调用|
|管理员 ADMIN|兼有普通用户权限，配置上游并测试连接，停启用户、调整余额、生成和检查兑换码、发布或撤回公告|管理员路径由服务端限制。普通用户直接访问返回 403|
|外部 API 客户端|以 sk- 令牌查询模型，发送普通 JSON 或逐段读取 SSE|只能调用已上架、具有可用渠道、符合令牌权限的模型|

功能划分为公开门户、账户与会话、模型目录、令牌管理、代理引擎、在线调试、交易与日志分析、后台运营。非功能目标包括无需外部模型即可演示、密钥不在列表暴露、请求过滤参数化、单次扣费原子化、失败可追溯及窄屏可用。

## 3. 概念结构

以下为 Mermaid E-R 图。实线表示物理外键，虚线表示模型代码关联与应用层使用关系。未使用的兑换码没有核销用户。路由前失败的调用允许没有渠道。公告面向访客与用户公开读取，不维护阅读者关联表。

```mermaid
erDiagram
    accounts ||--o{ api_keys : owns
    accounts ||--o{ call_logs : initiates
    accounts ||--o{ credits : receives
    accounts o|--o{ vouchers : redeems
    api_keys ||--o{ call_logs : authorizes
    channels o|--o{ call_logs : serves
    channels }o..o{ ai_models : supports
    api_keys }o..o{ ai_models : permits
    ai_models o|..o{ call_logs : identifies
    accounts {
        bigint id PK
        varchar username UK
        varchar role
        bigint balance
        bigint spent
    }
    api_keys {
        bigint id PK
        bigint user_id FK
        varchar digest UK
        bigint quota
        bigint spent
    }
    ai_models {
        bigint id PK
        varchar code UK
        int input_rate
        int output_rate
    }
    channels {
        bigint id PK
        varchar kind
        int priority
        int weight
    }
    call_logs {
        bigint id PK
        bigint user_id FK
        bigint key_id FK
        bigint channel_id FK
        varchar trace UK
        bigint cost
    }
    vouchers {
        bigint id PK
        varchar code UK
        bigint used_by FK
    }
    credits {
        bigint id PK
        bigint user_id FK
        bigint amount
    }
    notices {
        bigint id PK
        varchar title
        bit published
    }
```

## 4. 逻辑结构与数据字典

物理结构以 [sql/init.sql](../sql/init.sql) 为准。所有主键自增，金额用 BIGINT 整数点数。DATETIME(6) 按服务器本地时间存储，日志按服务器日历日统计，过期时间按同一时区输入。建议浏览器、JVM、MySQL 使用相同本地时区。BIT(1) 的 1 表示真。


### accounts · 用户

|字段|类型|约束|说明|
|---|---|---|---|
|id|BIGINT|PRIMARY KEY AUTO_INCREMENT|主键|
|username|VARCHAR(40)|NOT NULL UNIQUE|登录名|
|password_hash|VARCHAR(80)|NOT NULL|BCrypt密码摘要|
|role|VARCHAR(12)|NOT NULL|USER或ADMIN|
|enabled|BIT(1)|NOT NULL|是否启用|
|balance|BIGINT|NOT NULL|剩余点数|
|spent|BIGINT|NOT NULL|累计消费点数|
|revision|INT|NOT NULL|会话版本号|
|created_at|DATETIME(6)|NOT NULL|注册时间|

### api_keys · API 令牌

|字段|类型|约束|说明|
|---|---|---|---|
|id|BIGINT|PRIMARY KEY AUTO_INCREMENT|主键|
|user_id|BIGINT|NOT NULL FK → accounts.id|所属用户|
|name|VARCHAR(60)|NOT NULL|令牌名|
|digest|VARCHAR(64)|NOT NULL UNIQUE|令牌SHA256摘要|
|masked|VARCHAR(30)|NOT NULL|令牌掩码|
|ciphertext|VARCHAR(512)|NOT NULL|令牌密文|
|expires_at|DATETIME(6)|NULL|到期时间，空为永久|
|quota|BIGINT|NOT NULL|上限，0为不限|
|spent|BIGINT|NOT NULL|累计扣费|
|models|VARCHAR(1000)|NOT NULL|白名单，逗号分隔，空为全部|
|enabled|BIT(1)|NOT NULL|是否启用|
|deleted|BIT(1)|NOT NULL|软删除标记|
|created_at|DATETIME(6)|NOT NULL|创建时间|

### ai_models · 模型目录

|字段|类型|约束|说明|
|---|---|---|---|
|id|BIGINT|PRIMARY KEY AUTO_INCREMENT|主键|
|code|VARCHAR(100)|NOT NULL UNIQUE|API模型名|
|name|VARCHAR(100)|NOT NULL|展示名称|
|vendor|VARCHAR(40)|NOT NULL|厂商|
|context_size|INT|NOT NULL|上下文长度（K）|
|input_rate|INT|NOT NULL|输入倍率|
|output_rate|INT|NOT NULL|输出倍率|
|tags|VARCHAR(200)|NOT NULL|能力标签|
|enabled|BIT(1)|NOT NULL|是否上架|

### channels · 渠道

|字段|类型|约束|说明|
|---|---|---|---|
|id|BIGINT|PRIMARY KEY AUTO_INCREMENT|主键|
|name|VARCHAR(60)|NOT NULL|渠道名称|
|kind|VARCHAR(20)|NOT NULL|MOCK_DEMO或REAL_OPENAI|
|base_url|VARCHAR(512)|NOT NULL|兼容接口根地址|
|ciphertext|VARCHAR(2048)|NOT NULL|上游密钥密文|
|masked|VARCHAR(30)|NOT NULL|密钥掩码|
|models|VARCHAR(1000)|NOT NULL|支持的模型名列表|
|priority|INT|NOT NULL|优先级，越大越优先|
|weight|INT|NOT NULL|同优先级权重|
|enabled|BIT(1)|NOT NULL|是否启用|

### call_logs · 调用日志

|字段|类型|约束|说明|
|---|---|---|---|
|id|BIGINT|PRIMARY KEY AUTO_INCREMENT|主键|
|user_id|BIGINT|NOT NULL FK → accounts.id|用户|
|key_id|BIGINT|NOT NULL FK → api_keys.id|令牌|
|channel_id|BIGINT|NULL FK → channels.id|使用渠道|
|model|VARCHAR(100)|NOT NULL|请求模型|
|trace|VARCHAR(64)|NOT NULL UNIQUE|请求编号|
|status|INT|NOT NULL|结果状态码|
|prompt_tokens|BIGINT|NOT NULL|输入Token数|
|completion_tokens|BIGINT|NOT NULL|输出Token数|
|cost|BIGINT|NOT NULL|扣费点数|
|latency|BIGINT|NOT NULL|总耗时毫秒|
|detail|VARCHAR(240)|NOT NULL|结果摘要|
|created_at|DATETIME(6)|NOT NULL|记录时间|

### vouchers · 兑换码

|字段|类型|约束|说明|
|---|---|---|---|
|id|BIGINT|PRIMARY KEY AUTO_INCREMENT|主键|
|code|VARCHAR(50)|NOT NULL UNIQUE|随机兑换码|
|amount|BIGINT|NOT NULL|兑换点数|
|used_by|BIGINT|NULL FK → accounts.id|核销用户|
|used_at|DATETIME(6)|NULL|核销时间|
|created_at|DATETIME(6)|NOT NULL|生成时间|

### credits · 额度流水

|字段|类型|约束|说明|
|---|---|---|---|
|id|BIGINT|PRIMARY KEY AUTO_INCREMENT|主键|
|user_id|BIGINT|NOT NULL FK → accounts.id|用户|
|amount|BIGINT|NOT NULL|变动点数，可为负|
|reason|VARCHAR(100)|NOT NULL|变动来源|
|created_at|DATETIME(6)|NOT NULL|变动时间|

### notices · 系统公告

|字段|类型|约束|说明|
|---|---|---|---|
|id|BIGINT|PRIMARY KEY AUTO_INCREMENT|主键|
|title|VARCHAR(80)|NOT NULL|标题|
|body|VARCHAR(2000)|NOT NULL|正文|
|published|BIT(1)|NOT NULL|是否发布|
|updated_at|DATETIME(6)|NOT NULL|更新时间|

### 约束和索引说明

- 唯一索引覆盖用户名、令牌摘要、模型名、请求编号和兑换码。日志另建 idx_user_time(user_id, created_at) 支撑用户和日期筛选。外键引用的令牌通过软删除保持历史可追溯性。
- 为便于课程演示，令牌白名单、渠道模型集合采用半角逗号分隔模型代码，保存前逐项校验，路由精确匹配。未给令牌配置白名单代表允许全部。日志按当时请求保存模型字符串，保留无效模型失败记录。大规模系统可改为两张多对多关联表。
- 模型倍率和标签是目录种子数据，代表实验定价和能力示例。可用状态同时取决于上架开关和是否存在启用的匹配渠道，不承诺远端实时在线。
- credits 记录兑换和人工调额，消费流水保存在 call_logs，初始赠额直接记入 accounts.balance。核对余额时应计入初始赠额。

## 5. 文件组织和分层职责

```text
ai-api-hub/
├── pom.xml                       Maven 项目、依赖、Java 17 编译目标
├── mvnw.cmd / mvnw / .mvn/       Maven Wrapper
├── sql/init.sql                  建库、表、索引、种子数据
├── README.md
├── docs/REPORT_MATERIALS.md
└── src/
    ├── main/java/cn/zhilian/hub/
    │   ├── HubApplication.java   Spring Boot 入口
    │   ├── config/               WebConfig 注册拦截器和 BCrypt
    │   ├── common/               Result、BizException、GlobalExceptionHandler
    │   ├── controller/           Account、Console、Admin、Proxy 四组 HTTP 入口
    │   ├── dto/                  Requests 内的注册、令牌、渠道等输入记录
    │   ├── entity/               8 个 JPA 实体，机密属性禁止 JSON 序列化
    │   ├── repository/           JPA 查询、条件更新、行锁
    │   ├── security/             SessionGuard、Secrets
    │   ├── service/              KeyService、BillingService 接口
    │   │   └── impl/             权限校验、令牌维护、结算、核销与调额事务
    │   └── proxy/                Router、Usage、Upstream、MockUpstream、RealUpstream
    ├── main/resources/
    │   ├── application.yml       端口、数据源、主密钥
    │   └── static/
    │       ├── index.html        入口
    │       ├── app.js / ui.js    哈希路由、会话、接口封装和 SVG 图标
    │       ├── portal.js         首页、模型、文档、登录
    │       ├── examples.js       curl、Python、Java 示例
    │       ├── dashboard.js      ECharts 双轴趋势图和环形图
    │       ├── manage.js         日志、令牌、充值、个人设置与后台表单
    │       ├── play.js           SSE 增量解析、会话、计费展示
    │       ├── style.css         明暗主题和断点
    │       ├── img/              架构图、Logo、厂商品牌示意图和空状态
    │       └── vendor/           Vue、ECharts 及许可证
    └── test/java/cn/zhilian/hub/
        ├── ProxyTest.java
        ├── BillingTest.java
        └── RealUpstreamTest.java
```

## 6. 接口设计与核心原理

### 6.1 两种 Bearer 凭据

控制台 API 返回 `Result<T>`，字段为 code、message、data。GlobalExceptionHandler 将业务异常与参数异常映射为 HTTP 状态码。模型接口使用 OpenAI 风格对象，错误包含 error.message、error.type 和 error.code，方便现有客户端解析。

|HTTP 入口|凭据|用途|
|---|---|---|
|GET /api/public/catalog，POST /api/public/login、/register（同前缀）|无|目录、公告、登录注册|
|GET /api/me，PUT /api/password，POST /api/logout|JWT|用户与会话|
|GET、POST /api/keys，PUT、DELETE /api/keys/{id}|JWT|令牌管理|
|POST /api/keys/{id}/reveal，GET /api/keys/{id}/stats|JWT + 所属者|复制、调试取密钥和消费统计|
|GET /api/dashboard、/api/logs、/api/credits，POST /api/redeem|JWT|概览、分页日志和充值|
|/api/admin/channels、users、vouchers、notices|JWT + ADMIN|渠道、用户、兑换码和公告|
|GET /v1/models，POST /v1/chat/completions|sk- 令牌|目录和模型代理|

注册通过 @Valid 检查格式，服务端固定角色 USER。BCrypt 每次生成独立盐并保存摘要。登录成功后 SessionGuard 使用 HS256 签发有效期八小时的 JWT，subject 是用户 ID，rev 是会话版本。每次 API 请求验证签名和时间，然后读取数据库核对版本、账号状态和真实角色。浏览器用 sessionStorage 保存 JWT。注销、修改密码、账号启停都会增加版本，旧 JWT 随即失效。账号 API 的 JWT 与 API 令牌相互独立。

API 令牌由 SecureRandom 产生 32 字节随机数据，经 Base64 URL 编码并添加 sk- 前缀。数据库按 SHA-256 摘要检索。令牌和上游 Key 用 AES-GCM 加密并使用随机 12 字节 IV，列表只返回掩码。JWT 签名与加密使用不同用途前缀派生的密钥。只有本人凭登录 JWT 调用 reveal 可以获得自己的令牌，响应带 no-store。管理员接口不返回上游密钥明文。

### 6.2 代理调用时序

```mermaid
sequenceDiagram
    participant C as 调试台或外部程序
    participant G as ProxyController
    participant R as KeyService 与 Router
    participant U as Mock 或 Real 上游
    participant B as BillingService
    participant D as MySQL
    C->>G: POST /v1/chat/completions
    G->>R: 校验凭据、余额、模型和渠道
    R-->>G: 返回可用渠道
    G->>U: 请求模型
    alt stream 为 true
        loop 每个有效数据帧
            U-->>G: SSE delta
            G-->>C: data 帧并立即 flush
        end
    else 非流式
        U-->>G: JSON 响应体
    end
    U-->>G: usage 或估算依据
    G->>B: 实际用量、倍率、请求编号
    B->>D: 事务内条件扣款、令牌更新、写日志
    alt 结算成功
        D-->>B: commit
        G-->>C: JSON 或可选用量帧与 DONE
    else 结算失败
        D-->>B: rollback
        G->>B: 新事务记录零扣费失败日志
        G-->>C: HTTP 错误或流内 error
    end
```

1. KeyServiceImpl.authorize 检查摘要、软删除、启停、过期、令牌上限、账号和余额。请求体额外检查 messages、model、stream 与 temperature。日志从令牌验证通过且能识别请求模型后开始记录。缺失或无效凭据没有可归属的用户日志。
2. Router.select 先筛选启用且支持目标模型的渠道，取最高优先级。在该组的总权重范围内随机抽取整数，再按各渠道权重区间定位目标。例如权重 1 和 3 时理论概率为 25% 和 75%。不在数据库事务中等待上游。
3. MockUpstream 按 Unicode 码点拆分文本，先发角色、逐字发内容、最后发 stop。普通 JSON 与流式回复使用相同文本生成逻辑。真实转发通过 RestClient 写入渠道自己的 Authorization，保留请求其余 JSON 字段。连接超时 8 秒、读取超时 60 秒。逐行解析 UTF-8 SSE，按空行组合 data 内容，不转发上游原始错误正文。
4. 真实接口首选 usage.prompt_tokens 与 completion_tokens。缺失时分别按消息序列化文本与响应文本的码点数除以 3 向上取整，最小为 1。Mock 同样用估算。估算并非厂商分词器结果，hub.estimated 标记估算。SSE 请求传入 stream_options.include_usage=true 时才返回最终用量帧。
5. 浏览器用 fetch、TextDecoderStream 和残行缓存处理分块，拼接 delta.content。调试台显示本次耗时、Token 总数及扣费。普通响应先完成结算，流式响应可能在结算前已经展示文本。HTTP 头发出后不能更换状态码，故失败通过流内 error 通知。调用方应读取至结束并检查错误。

### 6.3 计费、行锁与并发

令牌上限约束累计消费，不随充值自动增加。费用公式为 **输入 Token × 输入倍率 + 输出 Token × 输出倍率**。例如 GPT-4o 输入 11、输出 31，则扣除 11 × 5 + 31 × 15 = 520 点。Usage.price 使用 Math.multiplyExact 和 Math.addExact 检测整数溢出。

下面是 BillingServiceImpl.settle 所使用的条件更新等价 SQL 摘要，参数由 JPA 绑定。令牌更新前还会使用 SELECT FOR UPDATE 锁定归属令牌并复核白名单。

```sql
UPDATE accounts SET balance = balance - :cost, spent = spent + :cost
WHERE id = :uid AND enabled = 1 AND balance >= :cost;

UPDATE api_keys SET spent = spent + :cost
WHERE id = :kid AND user_id = :uid AND enabled = 1 AND deleted = 0
  AND (expires_at IS NULL OR expires_at > :now)
  AND (quota = 0 OR spent + :cost <= quota);
```

两次更新必须各影响一行，否则抛出运行时异常。@Transactional 同时保护账户、令牌、成功日志，任一步失败全部回滚。失败日志单独写入，先锁定用户再插入，避免外键检查以反向顺序持有令牌与用户锁。日志记录请求编号、模型、令牌、渠道、状态、输入输出用量、耗时、费用和摘要，不存储聊天全文。

兑换通过唯一兑换码查询并加悲观写锁。若 used_by 已存在则返回 409。余额增加、写入 credits、标记核销在同一事务内完成。管理员调额复用条件更新保护余额非负。

### 6.4 数据统计与限制

- Dashboard 以服务器今日为终点补齐七个自然日，按用户聚合日志数量、Token、模型分布和耗时。请求数与平均耗时包含已记录的失败请求，累计消耗只计成功结算。日志查询由 JPA Specification 组合用户、模型、令牌、状态码和起止日期，结束日期包含当日，每页 10 条。
- 仿真会回显部分问题、模型名与消息数，系统提示词和温度只在真实渠道影响推理。真实渠道仅对兼容 Chat Completions 的服务有效。厂商特定参数和模型可用性需单独确认。
- 使用完成后结算，所以并发和流式输出只能保证余额不会扣成负数，不能保证用户在不足支付整次费用时完全收不到流式内容。生产环境还需预算预占、超时补偿、速率限制、注册审核与更严格的上游地址策略。当前系统未对接真实支付。

## 7. 测试与验收

### 实机截图

下列图片来自独立 MySQL 测试库，展示不同阶段的真实页面。计数随操作累积，首次启动时应以实际数据为准。

|页面|可观察内容|
|---|---|
|[门户首页](screenshots/home.png)|模型网关示意图、平台指标和热门模型|
|[模型广场](screenshots/models.png)|模型标签、筛选条件和输入输出倍率|
|[在线调试](screenshots/play.png)|请求参数、逐字回复完成后的用量与耗时|
|[调用日志](screenshots/logs.png)|筛选条件、模型、状态、费用和请求耗时|
|[数据概览](screenshots/dashboard.png)|余额、累计消耗、七日趋势以及模型占比|

### 自动化测试

|测试类|场景|预期|
|---|---|---|
|ProxyTest|令牌缺失、禁用、过期、无余额、超限|返回相应业务状态，有效令牌放行|
|ProxyTest|模型精确匹配、优先级和缺少渠道|高优先级优先，找不到返回 503|
|ProxyTest|Mock JSON 与逐字流、Unicode|拼接文本相同，结束原因为 stop，用量一致|
|ProxyTest|倍率与溢出|普通计算正确，异常数值不静默溢出|
|BillingTest|令牌不足导致第二次更新失败|用户余额回滚，无成功日志|
|BillingTest|余额 100，两个线程各扣 60|一笔成功，账户余 40，令牌已用 60|
|BillingTest|重复兑换|第二次返回 409，余额只增一次|
|RealUpstreamTest|回环 HTTP 服务接收真实 RestClient 请求|Bearer、普通 JSON、SSE 内容及实际用量解析正确|

### 手工验收清单

- [ ] 首页在桌面与窄屏正常展示，明暗主题切换，三种示例复制后与页面一致。
- [ ] 切换可用与不可用筛选，检查下架模型不出现在可调用列表。
- [ ] 注册、登录、改密、退出。验证旧 JWT 失效，USER 调用 /api/admin/users 收到 403。
- [ ] 创建令牌，复制、编辑、启停、设置过期与白名单，验证禁用和过期返回 401，越权模型返回 403，其他账号不能读取密钥。
- [ ] 调用 /v1/models、普通对话、流式对话。检查 [DONE]、usage、hub.cost 与调用编号。
- [ ] 打开在线调试切换模型、系统提示词、温度，连续发两轮消息，查看耗时和用量。
- [ ] 用调试台制造多次请求，按模型、令牌、状态、日期筛选，翻页并打开详情，与仪表盘数字核对。
- [ ] 管理员批量生成兑换码，用普通用户核销并重试，检查额度流水，管理员查看核销状态。
- [ ] 管理员调整额度、停用和恢复用户。发布、编辑和撤下公告，刷新首页检查变化。
- [ ] 创建一个高优先级 Mock 渠道，测试连接，确认日志中的渠道编号，停用后请求回到原渠道。
- [ ] 将令牌额度设置为只够一次同样的调用，并发请求，确认只有一个成功，其他 429，账单未重复扣减。

### curl 复现实例

以下命令适用于 Git Bash，Windows PowerShell 的完整版本见 [README](../README.md#3-接口实测)。先把复制出的密钥设为 HUB_KEY。

```bash
read -rs HUB_KEY
curl -sS http://localhost:8080/v1/models -H "Authorization: Bearer $HUB_KEY"

curl -sS http://localhost:8080/v1/chat/completions \
  -H "Authorization: Bearer $HUB_KEY" -H "Content-Type: application/json" \
  -d '{"model":"gpt-4o","messages":[{"role":"user","content":"你好"}]}'

curl -N http://localhost:8080/v1/chat/completions \
  -H "Authorization: Bearer $HUB_KEY" -H "Content-Type: application/json" \
  -d '{"model":"gpt-4o","stream":true,"stream_options":{"include_usage":true},"messages":[{"role":"user","content":"你好"}]}'

curl -i http://localhost:8080/v1/models
```

最后一条缺少 Authorization，应返回 401。可在 mysql 客户端执行以下只读查询核对最近记录。

```sql
USE ai_api_hub;
SELECT id, username, balance, spent FROM accounts;
SELECT id, user_id, name, quota, spent FROM api_keys;
SELECT trace, model, key_id, channel_id, status, prompt_tokens, completion_tokens, cost, latency
FROM call_logs ORDER BY id DESC LIMIT 10;
```

### 本次开发验证记录

Windows、JDK 17、MySQL 8.0.46 独立实例完成建库与启动验证。Maven 共 8 项测试，失败 0，错误 0。浏览器以 demo 创建令牌发送“你好”，一次仿真请求共 42 Tokens，消费 520 点，余额从 100,000 降至 99,480 点。该数据来自隔离测试库，重新执行初始化脚本建立新库后不含这些调用记录。

并发联调时曾观察到失败日志的外键锁与扣款顺序冲突。修改失败日志写入顺序后，连续三轮六路请求均为一次成功和五次 429。真实适配器验证使用本机回环 HTTP 服务，未使用外部厂商账号或付费密钥。
