SET @session_user_id_exists = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'ai_chat_session' AND column_name = 'user_id');
SET @session_user_id_sql = IF(@session_user_id_exists = 0,
  'ALTER TABLE ai_chat_session ADD COLUMN user_id BIGINT NULL AFTER id, ADD KEY idx_ai_chat_session_user_id (user_id, deleted, updated_at)',
  'SELECT 1');
PREPARE session_user_id_stmt FROM @session_user_id_sql;
EXECUTE session_user_id_stmt;
DEALLOCATE PREPARE session_user_id_stmt;

UPDATE ai_chat_session s
JOIN sys_user u ON u.username = s.username AND u.deleted = 0
SET s.user_id = u.id
WHERE s.user_id IS NULL;

SET @permission_code_exists = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'sys_menu' AND column_name = 'permission_code');
SET @permission_code_sql = IF(@permission_code_exists = 0,
  'ALTER TABLE sys_menu ADD COLUMN permission_code VARCHAR(120) NULL AFTER code',
  'SELECT 1');
PREPARE permission_code_stmt FROM @permission_code_sql;
EXECUTE permission_code_stmt;
DEALLOCATE PREPARE permission_code_stmt;

CREATE TABLE IF NOT EXISTS sensitive_rule (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  keyword_pattern VARCHAR(500) NOT NULL,
  match_type VARCHAR(20) NOT NULL,
  category VARCHAR(80) NOT NULL,
  severity VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
  action VARCHAR(20) NOT NULL DEFAULT 'BLOCK',
  enabled TINYINT NOT NULL DEFAULT 1,
  description VARCHAR(500) NULL,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  KEY idx_sensitive_rule_status (enabled, deleted, category),
  KEY idx_sensitive_rule_type (match_type, action)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS user_agreement_acceptance (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  agreement_version VARCHAR(30) NOT NULL,
  privacy_version VARCHAR(30) NOT NULL,
  accepted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_agreement_version (user_id, agreement_version, privacy_version),
  KEY idx_user_agreement_user (user_id, accepted_at),
  CONSTRAINT fk_user_agreement_user FOREIGN KEY (user_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS ai_content_audit (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  session_id BIGINT NULL,
  user_message_id BIGINT NULL,
  assistant_message_id BIGINT NULL,
  content_type VARCHAR(30) NOT NULL,
  input_content LONGTEXT NULL,
  output_content LONGTEXT NULL,
  content_summary VARCHAR(1000) NULL,
  matched_rule_ids VARCHAR(1000) NULL,
  matched_categories VARCHAR(500) NULL,
  machine_review_status VARCHAR(40) NOT NULL DEFAULT 'PENDING',
  machine_review_result VARCHAR(1000) NULL,
  human_review_status VARCHAR(40) NOT NULL DEFAULT 'NOT_REQUIRED',
  human_review_result VARCHAR(1000) NULL,
  reviewer_user_id BIGINT NULL,
  review_comment VARCHAR(1000) NULL,
  final_review_status VARCHAR(40) NOT NULL DEFAULT 'PENDING',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_ai_audit_user_time (user_id, created_at),
  KEY idx_ai_audit_status (machine_review_status, human_review_status, final_review_status),
  KEY idx_ai_audit_session (session_id, created_at),
  CONSTRAINT fk_ai_audit_user FOREIGN KEY (user_id) REFERENCES sys_user(id),
  CONSTRAINT fk_ai_audit_session FOREIGN KEY (session_id) REFERENCES ai_chat_session(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS ai_content_review_history (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  audit_id BIGINT NOT NULL,
  review_type VARCHAR(20) NOT NULL,
  reviewer_user_id BIGINT NULL,
  before_status VARCHAR(40) NULL,
  after_status VARCHAR(40) NOT NULL,
  comment VARCHAR(1000) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_ai_review_history_audit (audit_id, created_at),
  CONSTRAINT fk_ai_review_history_audit FOREIGN KEY (audit_id) REFERENCES ai_content_audit(id),
  CONSTRAINT fk_ai_review_history_user FOREIGN KEY (reviewer_user_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS ai_message_feedback (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  session_id BIGINT NOT NULL,
  message_id BIGINT NOT NULL,
  feedback_type VARCHAR(30) NOT NULL,
  feedback_content VARCHAR(1000) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_ai_message_feedback_user_message (user_id, message_id),
  KEY idx_ai_feedback_time (created_at),
  CONSTRAINT fk_ai_feedback_user FOREIGN KEY (user_id) REFERENCES sys_user(id),
  CONSTRAINT fk_ai_feedback_session FOREIGN KEY (session_id) REFERENCES ai_chat_session(id),
  CONSTRAINT fk_ai_feedback_message FOREIGN KEY (message_id) REFERENCES ai_chat_message(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO sensitive_rule (keyword_pattern, match_type, category, severity, action, enabled, description)
SELECT x.keyword_pattern, x.match_type, x.category, x.severity, x.action, 1, x.description
FROM (
  SELECT '1[3-9][0-9]{9}' AS keyword_pattern, 'REGEX' AS match_type, 'PHONE' AS category, 'HIGH' AS severity, 'BLOCK' AS action, 'Phone number format' AS description
  UNION ALL SELECT '[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}', 'REGEX', 'EMAIL', 'HIGH', 'BLOCK', 'Email format'
  UNION ALL SELECT '[0-9]{16,19}', 'REGEX', 'BANK_CARD', 'HIGH', 'BLOCK', 'Bank card format'
  UNION ALL SELECT '[0-9]{17}[0-9Xx]', 'REGEX', 'ID_DOCUMENT', 'HIGH', 'BLOCK', 'Identity document format'
  UNION ALL SELECT '(api[_ -]?key|authorization|password|secret)\\s*[:=]\\s*[^\\s]+', 'REGEX', 'CREDENTIAL', 'CRITICAL', 'BLOCK', 'Credential pattern'
  UNION ALL SELECT 'sk-[A-Za-z0-9]{20,}', 'REGEX', 'CREDENTIAL', 'CRITICAL', 'BLOCK', 'Model key pattern'
  UNION ALL SELECT 'ZZX811_DEFAULT_SENSITIVE_EXAMPLE', 'CONTAINS', 'CUSTOM', 'HIGH', 'BLOCK', 'Disabled test-safe placeholder'
) x
WHERE NOT EXISTS (
  SELECT 1 FROM sensitive_rule r
  WHERE r.keyword_pattern = x.keyword_pattern AND r.match_type = x.match_type AND r.deleted = 0
);

UPDATE sensitive_rule SET enabled = 0 WHERE keyword_pattern = 'ZZX811_DEFAULT_SENSITIVE_EXAMPLE' AND deleted = 0;

INSERT INTO sys_menu (code, permission_code, name, parent_id, route_path, component_path, icon, sort_order, visible, status_code, remark)
SELECT 'ai_management', NULL, 'AI Management', NULL, '/ai-management', 'views/ai/AiManagement.vue', 'ChatDotRound', 3, 1, 'enabled', 'AI safety and review management'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE code = 'ai_management' AND deleted = 0);

INSERT INTO sys_menu (code, permission_code, name, parent_id, route_path, component_path, icon, sort_order, visible, status_code, remark)
SELECT 'ai_audit_logs', 'ai:audit:view', 'AI Logs', p.id, '/ai-management/logs', 'views/ai/AiManagement.vue', 'Document', 1, 1, 'enabled', 'AI audit logs'
FROM sys_menu p WHERE p.code = 'ai_management' AND p.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE code = 'ai_audit_logs' AND deleted = 0);
INSERT INTO sys_menu (code, permission_code, name, parent_id, route_path, component_path, icon, sort_order, visible, status_code, remark)
SELECT 'ai_content_review', 'ai:audit:review', 'Content Review', p.id, '/ai-management/review', 'views/ai/AiManagement.vue', 'List', 2, 1, 'enabled', 'AI content review'
FROM sys_menu p WHERE p.code = 'ai_management' AND p.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE code = 'ai_content_review' AND deleted = 0);
INSERT INTO sys_menu (code, permission_code, name, parent_id, route_path, component_path, icon, sort_order, visible, status_code, remark)
SELECT 'ai_sensitive_rules', 'ai:sensitive:manage', 'Sensitive Rules', p.id, '/ai-management/sensitive-rules', 'views/ai/AiManagement.vue', 'Warning', 3, 1, 'enabled', 'Sensitive rule management'
FROM sys_menu p WHERE p.code = 'ai_management' AND p.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE code = 'ai_sensitive_rules' AND deleted = 0);
INSERT INTO sys_menu (code, permission_code, name, parent_id, route_path, component_path, icon, sort_order, visible, status_code, remark)
SELECT 'ai_feedback', 'ai:feedback:view', 'AI Feedback', p.id, '/ai-management/feedback', 'views/ai/AiManagement.vue', 'ChatLineSquare', 4, 1, 'enabled', 'AI answer feedback'
FROM sys_menu p WHERE p.code = 'ai_management' AND p.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE code = 'ai_feedback' AND deleted = 0);

INSERT INTO sys_role_menu (role_id, menu_id, remark)
SELECT r.id, m.id, 'V22 AI management permission'
FROM sys_role r JOIN sys_menu m ON m.code IN ('ai_management', 'ai_audit_logs', 'ai_content_review', 'ai_sensitive_rules', 'ai_feedback') AND m.deleted = 0
WHERE r.code = 'admin' AND r.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = m.id AND rm.deleted = 0);
