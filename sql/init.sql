-- MySQL 8.0 • 仅建库和补充初始数据，不清空旧表
SET NAMES utf8mb4;
CREATE DATABASE IF NOT EXISTS ai_api_hub CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE ai_api_hub;

CREATE TABLE IF NOT EXISTS accounts (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  username VARCHAR(40) NOT NULL UNIQUE COMMENT '登录名',
  password_hash VARCHAR(80) NOT NULL COMMENT 'BCrypt密码摘要',
  role VARCHAR(12) NOT NULL COMMENT 'USER或ADMIN',
  enabled BIT(1) NOT NULL COMMENT '是否启用',
  balance BIGINT NOT NULL COMMENT '剩余点数',
  spent BIGINT NOT NULL COMMENT '累计消费点数',
  revision INT NOT NULL COMMENT '会话版本号',
  created_at DATETIME(6) NOT NULL COMMENT '注册时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS api_keys (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  user_id BIGINT NOT NULL COMMENT '所属用户',
  name VARCHAR(60) NOT NULL COMMENT '令牌名',
  digest VARCHAR(64) NOT NULL UNIQUE COMMENT '令牌SHA256摘要',
  masked VARCHAR(30) NOT NULL COMMENT '令牌掩码',
  ciphertext VARCHAR(512) NOT NULL COMMENT '令牌密文',
  expires_at DATETIME(6) NULL COMMENT '到期时间，空为永久',
  quota BIGINT NOT NULL COMMENT '上限，0为不限',
  spent BIGINT NOT NULL COMMENT '累计扣费',
  models VARCHAR(1000) NOT NULL COMMENT '白名单，逗号分隔，空为全部',
  enabled BIT(1) NOT NULL COMMENT '是否启用',
  deleted BIT(1) NOT NULL COMMENT '软删除标记',
  created_at DATETIME(6) NOT NULL COMMENT '创建时间',
  FOREIGN KEY (user_id) REFERENCES accounts(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS ai_models (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  code VARCHAR(100) NOT NULL UNIQUE COMMENT 'API模型名',
  name VARCHAR(100) NOT NULL COMMENT '展示名称',
  vendor VARCHAR(40) NOT NULL COMMENT '厂商',
  context_size INT NOT NULL COMMENT '上下文长度（K）',
  input_rate INT NOT NULL COMMENT '输入倍率',
  output_rate INT NOT NULL COMMENT '输出倍率',
  tags VARCHAR(200) NOT NULL COMMENT '能力标签',
  enabled BIT(1) NOT NULL COMMENT '是否上架'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS channels (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  name VARCHAR(60) NOT NULL COMMENT '渠道名称',
  kind VARCHAR(20) NOT NULL COMMENT 'MOCK_DEMO或REAL_OPENAI',
  base_url VARCHAR(512) NOT NULL COMMENT '兼容接口根地址',
  ciphertext VARCHAR(2048) NOT NULL COMMENT '上游密钥密文',
  masked VARCHAR(30) NOT NULL COMMENT '密钥掩码',
  models VARCHAR(1000) NOT NULL COMMENT '支持的模型名列表',
  priority INT NOT NULL COMMENT '优先级，越大越优先',
  weight INT NOT NULL COMMENT '同优先级权重',
  enabled BIT(1) NOT NULL COMMENT '是否启用'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS call_logs (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  user_id BIGINT NOT NULL COMMENT '用户',
  key_id BIGINT NOT NULL COMMENT '令牌',
  channel_id BIGINT NULL COMMENT '使用渠道',
  model VARCHAR(100) NOT NULL COMMENT '请求模型',
  trace VARCHAR(64) NOT NULL UNIQUE COMMENT '请求编号',
  status INT NOT NULL COMMENT '结果状态码',
  prompt_tokens BIGINT NOT NULL COMMENT '输入Token数',
  completion_tokens BIGINT NOT NULL COMMENT '输出Token数',
  cost BIGINT NOT NULL COMMENT '扣费点数',
  latency BIGINT NOT NULL COMMENT '总耗时毫秒',
  detail VARCHAR(240) NOT NULL COMMENT '结果摘要',
  created_at DATETIME(6) NOT NULL COMMENT '记录时间',
  FOREIGN KEY (user_id) REFERENCES accounts(id),
  FOREIGN KEY (key_id) REFERENCES api_keys(id),
  FOREIGN KEY (channel_id) REFERENCES channels(id),
  INDEX idx_user_time(user_id,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS vouchers (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  code VARCHAR(50) NOT NULL UNIQUE COMMENT '随机兑换码',
  amount BIGINT NOT NULL COMMENT '兑换点数',
  used_by BIGINT NULL COMMENT '核销用户',
  used_at DATETIME(6) NULL COMMENT '核销时间',
  created_at DATETIME(6) NOT NULL COMMENT '生成时间',
  FOREIGN KEY (used_by) REFERENCES accounts(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS credits (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  user_id BIGINT NOT NULL COMMENT '用户',
  amount BIGINT NOT NULL COMMENT '变动点数，可为负',
  reason VARCHAR(100) NOT NULL COMMENT '变动来源',
  created_at DATETIME(6) NOT NULL COMMENT '变动时间',
  FOREIGN KEY (user_id) REFERENCES accounts(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS notices (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  title VARCHAR(80) NOT NULL COMMENT '标题',
  body VARCHAR(2000) NOT NULL COMMENT '正文',
  published BIT(1) NOT NULL COMMENT '是否发布',
  updated_at DATETIME(6) NOT NULL COMMENT '更新时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT IGNORE INTO accounts VALUES
 (1,'admin','$2b$10$99IAjxraWMSrhwcFmfUHt./tXuyt3MeLjd7oQeTS08vHFdh1NfvxS','ADMIN',1,1000000,0,0,NOW()),
 (2,'demo','$2b$10$NuJHmzbRhuwMbZX4LNIhMOUABjwwaZoYjuVi4BRXA2W.8R9MKulI2','USER',1,100000,0,0,NOW());

INSERT IGNORE INTO ai_models VALUES
 (1,'gpt-4o','GPT-4o','OpenAI',128,5,15,'多模态,视觉,对话',1),
 (2,'claude-3-5-sonnet','Claude 3.5 Sonnet','Anthropic',200,6,30,'编程,写作,视觉',1),
 (3,'gemini-2.5-pro','Gemini 2.5 Pro','Google',1024,3,20,'长文本,推理,多模态',1),
 (4,'deepseek-r1','DeepSeek-R1','DeepSeek',64,1,4,'深度推理,数学',1),
 (5,'qwen-plus','Qwen Plus','Qwen',128,1,3,'中文,对话',1),
 (6,'glm-4-plus','GLM-4 Plus','Zhipu',128,2,6,'长文本,对话',1),
 (7,'gpt-4o-mini','GPT-4o mini','OpenAI',128,1,2,'视觉,对话',1),
 (8,'deepseek-chat','DeepSeek V3','DeepSeek',64,1,2,'编程,对话',1),
 (9,'claude-3-haiku','Claude 3 Haiku','Anthropic',200,1,5,'写作,对话',0);

INSERT IGNORE INTO channels VALUES
 (1,'本地仿真通道','MOCK_DEMO','','','','gpt-4o,claude-3-5-sonnet,gemini-2.5-pro,deepseek-r1,qwen-plus,glm-4-plus,gpt-4o-mini,deepseek-chat',0,100,1);
INSERT IGNORE INTO notices VALUES
 (1,'欢迎使用智联中转','初始渠道为本地仿真。请在 API 令牌页面创建令牌，即可体验流式对话与模拟计费。',1,NOW());
INSERT IGNORE INTO vouchers VALUES (1,'HUB-DEMO-2026',10000,NULL,NULL,NOW());
