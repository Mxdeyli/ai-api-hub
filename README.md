# 智联中转 · AI API Hub

《JavaWeb 应用程序设计》课程实验。一个 Spring Boot 进程同时提供门户、Vue 控制台、管理后台和 OpenAI 兼容接口。默认用内置仿真渠道完成对话、流式输出、用量统计与扣费。无需付费 API Key、Node.js、Docker 或图形数据库工具。

- [实验报告素材、E-R 图、完整数据字典、验收表](docs/REPORT_MATERIALS.md)
- [初始化 SQL](sql/init.sql) · [应用配置](src/main/resources/application.yml) · [启动类](src/main/java/cn/zhilian/hub/HubApplication.java)

## 1. Windows 快速启动

准备 JDK 17、MySQL Server 8.x 与 mysql 命令行客户端、IntelliJ IDEA、Maven 3.9.x。也可使用项目附带的 Maven Wrapper。首次下载 Maven 及依赖需要联网。以下命令在项目根目录执行。

### 导入 MySQL

确认 MySQL 服务正在运行。安装时若服务名是 MySQL80，可在管理员终端运行 `net start MySQL80`。`mysql --version` 应显示 8.x。找不到命令时，把 MySQL 安装目录的 bin 子目录加入 PATH。

在 **CMD** 执行并按提示输入 MySQL root 密码。

```cmd
mysql -u root -p < sql/init.sql
mysql -u root -p -e "USE ai_api_hub; SHOW TABLES; SELECT username,role FROM accounts;"
```

PowerShell 不支持上面第一行的输入重定向，可改用原生客户端的 source 命令。

```powershell
mysql -u root -p --default-character-set=utf8mb4 -e "source sql/init.sql"
```

脚本使用 utf8mb4，建库 ai_api_hub、8 张 InnoDB 表、两个账号、9 个模型目录项、一个演示渠道、一条公告和一张一次性兑换码。默认 8 个模型可用，1 个下架用于筛选演示。脚本使用 IF NOT EXISTS 和 INSERT IGNORE，重复导入不会清空旧数据，也不会重置修改过的密码、兑换码或更新旧表结构。请使用没有同名业务表的实验库。

### 配置和运行

1. 在 IDEA 中打开项目根目录或 pom.xml，按 Maven 项目导入，Project SDK、Maven Runner JRE 选择 JDK 17。等待依赖下载完成。
2. 在 Run/Debug Configurations 的 Environment variables 设置 `DB_PASSWORD` 为本机数据库密码。也可直接改 application.yml 中 datasource 的三个配置项。默认连接 127.0.0.1 端口 3306，用户名 root，密码占位值 123456。默认密码只用于实验，不要提交真实密码。
3. 运行 `cn.zhilian.hub.HubApplication`，工作目录保持为项目根目录。看到 Started HubApplication 后打开 [http://localhost:8080](http://localhost:8080)。访问 [/api/public/catalog](http://localhost:8080/api/public/catalog) 可验证数据库与模型目录。
4. 注册个人账号或使用已获授权的演示账号登录。进入「API 令牌」→「新增令牌」，设置名称并保存。点击掩码复制完整密钥。进入在线调试，选令牌和模型发送消息，再查看调用日志和数据概览。

也可用 **PowerShell** 启动。若 java -version 显示其他版本，先在当前终端将 JAVA_HOME 指向 JDK 17，检查 Maven 输出的 Java version。

```powershell
$env:DB_PASSWORD = '替换成本机数据库密码'
.\mvnw.cmd -v
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

已安装 Maven 时可直接使用 `mvn test`、`mvn spring-boot:run`。另可用 `mvn clean package` 然后 `java -jar target/ai-api-hub-1.0.0.jar`。测试使用内存 H2 和回环 HTTP 服务，无需访问本机 MySQL 或外部模型商。

|配置项|默认值|用途|
|---|---|---|
|DB_HOST、DB_PORT|127.0.0.1、3306|MySQL 地址和端口|
|DB_USER、DB_PASSWORD|root、123456|建议使用仅能读写实验库的独立用户|
|PORT、BIND_ADDRESS|8080、127.0.0.1|HTTP 端口和监听地址|
|HUB_SECRET|首次运行自动生成|可显式提供至少 32 字符的高熵随机秘密|

未设置 HUB_SECRET 时工作目录会生成 **.hub-master.key**。它和数据库配套使用，请单独保管、备份，勿上传或分发。工作目录改变、秘密丢失或更换会导致旧 JWT 失效，已有令牌及上游密钥无法解密，需要恢复原秘密或重新创建密钥。测试用的密钥与实际运行相互独立。

## 2. 演示账号

|角色|用户名|初始点数|
|---|---|---:|
|管理员|admin|1,000,000|
|普通用户|demo|100,000|

初始化脚本只保存演示账号的 BCrypt 摘要，公开仓库不分发登录密码。普通用户可直接注册。在自己管理的本地实验库中，如需管理权限，先在页面注册并确认登录自己的账号，再用 MySQL 客户端执行以下语句。将 `your_username` 替换为刚注册的用户名，确认更新了 1 行后重新登录。

```sql
USE ai_api_hub;
UPDATE accounts SET role = 'ADMIN', revision = revision + 1
WHERE username = 'your_username' AND role = 'USER';
```

接入真实渠道前，请在「用户管理」停用未使用的预置账号。

新注册用户获得 10,000 点。初始兑换码 `HUB-DEMO-2026` 可兑换 10,000 点，仅限一次。出于隔离考虑不预置共享 API 令牌。账号登录使用 JWT，调用模型使用用户自行创建的 sk- 令牌。管理员同时拥有普通用户功能。退出或改密会使该账号所有浏览器会话失效。

## 3. 接口实测

PowerShell 下显式调用 curl.exe。先在令牌管理页点击掩码复制自己的密钥。以下方法用 UTF-8 文件传递 JSON，兼容旧版 Windows PowerShell 的引号处理。

```powershell
$env:HUB_KEY = Read-Host '粘贴自己的 sk- 令牌'
$base = 'http://localhost:8080/v1'
$auth = "Authorization: Bearer $env:HUB_KEY"
curl.exe -sS "$base/models" -H $auth

$file = [IO.Path]::GetTempFileName()
$body = @{model='gpt-4o'; messages=@(@{role='user';content='你好，测试中转'})}
[IO.File]::WriteAllText($file, ($body | ConvertTo-Json -Depth 6), [Text.UTF8Encoding]::new($false))
curl.exe -sS "$base/chat/completions" -H $auth -H 'Content-Type: application/json' --data-binary "@$file"

$body.stream = $true
$body.stream_options = @{include_usage=$true}
[IO.File]::WriteAllText($file, ($body | ConvertTo-Json -Depth 6), [Text.UTF8Encoding]::new($false))
curl.exe -N "$base/chat/completions" -H $auth -H 'Content-Type: application/json' --data-binary "@$file"
Remove-Item -LiteralPath $file
```

第一条列出令牌允许的可用模型，第二条返回 choices、usage 和 hub，第三条逐段输出 data 帧、用量帧与 [DONE]。控制台用量与 hub.cost 对应。网页的接入文档另有 Bash curl、Python 和 Java 示例，可一键复制。

## 4. 从仿真切换到真实上游

管理员进入上游渠道，新增 REAL_OPENAI，填受信任的兼容根地址（如 `https://api.openai.com/v1`）、密钥和模型，权重设 100，优先级设为 1，高于预置仿真渠道的 0。可先关闭启用选项，保存后用“测试”向第一个所选模型发出一次真实请求，再启用。真实测试可能产生供应商费用。仅使用已获授权的服务，优先选择 HTTPS，模型标识必须与上游一致。

- 接口自动追加 `/chat/completions`。相同优先级按权重随机选择。已选渠道失败后直接返回错误，不自动重发或切换成仿真回复，避免重复付费。关闭真实渠道可恢复默认演示。
- 上游密钥只在管理员录入时出现，数据库保存 AES-GCM 密文，列表只显示末四位。编辑同一地址可留空保留，换地址必须重新输入。切换为仿真会清空该渠道密钥。
- 若要接入新标识，先按 sql/init.sql 的 ai_models 字段增加目录行，再在后台分配渠道。目录倍率是课程自定义点数，不等于厂商报价。仿真不进行真实推理。
- 支持常规 Chat Completions JSON 与 SSE。真实用量优先采用返回的 usage。未返回有效用量时采用字符估算，详见实验报告。流式输出后才确定最终扣费，客户端应检查流中的 error 和最终用量帧。
- 本项目面向本地教学。接入付费渠道前须修改默认账号密码，考虑限制公开注册、限制请求量与上游支出。不要将默认配置直接暴露在公网。

## 5. 排查与结构

- 数据库连接失败时先用 `mysql -h 127.0.0.1 -P 3306 -u root -p` 验证密码和端口。表结构验证失败时核对 SQL 版本，应用不会自动删改已有业务表。
- 端口占用可在 IDEA 环境变量中设 `PORT=8081` 并同步更改访问地址。令牌请求出现 401 时，检查是否误用了登录 JWT、令牌是否过期或已停用。402 表示用户余额不足，429 表示令牌额度不足或结算时已失效。
- 服务端分层位于 `src/main/java/cn/zhilian/hub`，前端源文件和本地依赖位于 `src/main/resources/static`。Vue 和 ECharts 许可证见 vendor 目录。测试在 `src/test/java`。详细目录、接口链路、数据库字段与评分验收步骤见 [报告素材](docs/REPORT_MATERIALS.md)。
