CREATE DATABASE IF NOT EXISTS energy_check DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE energy_check;

CREATE TABLE IF NOT EXISTS app_record (
  collection_name VARCHAR(64) NOT NULL,
  record_id VARCHAR(128) NOT NULL,
  payload JSON NOT NULL,
  sort_order BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (collection_name, record_id),
  KEY idx_app_record_collection_order (collection_name, sort_order)
);

CREATE TABLE customer (
  id VARCHAR(64) PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  type VARCHAR(40) NOT NULL,
  region VARCHAR(120),
  contact VARCHAR(60),
  phone VARCHAR(40),
  stage VARCHAR(40),
  cooperation VARCHAR(40),
  remark VARCHAR(500),
  created_by VARCHAR(64),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_by VARCHAR(64),
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT DEFAULT 0
);

CREATE TABLE building (
  id VARCHAR(64) PRIMARY KEY,
  customer_id VARCHAR(64) NOT NULL,
  name VARCHAR(120) NOT NULL,
  type VARCHAR(60) NOT NULL,
  area DECIMAL(14,2) NOT NULL,
  floors INT,
  users INT,
  open_time VARCHAR(60),
  ac_type VARCHAR(60),
  lighting_type VARCHAR(60),
  has_sub_meter TINYINT DEFAULT 0,
  has_water_meter TINYINT DEFAULT 0,
  created_by VARCHAR(64),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_by VARCHAR(64),
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT DEFAULT 0
);

CREATE TABLE enterprise (
  id VARCHAR(64) PRIMARY KEY,
  customer_id VARCHAR(64) NOT NULL,
  name VARCHAR(120) NOT NULL,
  industry VARCHAR(80) NOT NULL,
  product VARCHAR(120),
  annual_output_value DECIMAL(16,2),
  annual_output DECIMAL(16,2),
  area DECIMAL(14,2),
  employees INT,
  energies VARCHAR(255),
  key_equipment VARCHAR(500),
  key_energy_user TINYINT DEFAULT 0,
  carbon_need TINYINT DEFAULT 0,
  created_by VARCHAR(64),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_by VARCHAR(64),
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT DEFAULT 0
);

CREATE TABLE device (
  id VARCHAR(64) PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  code VARCHAR(80) NOT NULL UNIQUE,
  type VARCHAR(60) NOT NULL,
  object_type VARCHAR(40) NOT NULL,
  object_id VARCHAR(64) NOT NULL,
  location VARCHAR(160),
  protocol VARCHAR(40),
  online_status VARCHAR(40),
  created_by VARCHAR(64),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_by VARCHAR(64),
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT DEFAULT 0
);

CREATE TABLE measure_point (
  id VARCHAR(64) PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  code VARCHAR(80) NOT NULL UNIQUE,
  device_id VARCHAR(64) NOT NULL,
  data_type VARCHAR(40) NOT NULL,
  unit VARCHAR(40) NOT NULL,
  energy_type VARCHAR(40) NOT NULL,
  in_analysis TINYINT DEFAULT 1,
  in_check TINYINT DEFAULT 1,
  created_by VARCHAR(64),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_by VARCHAR(64),
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT DEFAULT 0
);

CREATE TABLE energy_data (
  id VARCHAR(64) PRIMARY KEY,
  point_code VARCHAR(80) NOT NULL,
  data_time DATETIME NOT NULL,
  value DECIMAL(18,4) NOT NULL,
  unit VARCHAR(40) NOT NULL,
  energy_type VARCHAR(40) NOT NULL,
  granularity VARCHAR(40) NOT NULL,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_point_time (point_code, data_time)
);

CREATE TABLE diagnosis_rule (
  id VARCHAR(64) PRIMARY KEY,
  code VARCHAR(40) NOT NULL UNIQUE,
  name VARCHAR(120) NOT NULL,
  type VARCHAR(40) NOT NULL,
  threshold VARCHAR(255),
  severity VARCHAR(40),
  created_by VARCHAR(64),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_by VARCHAR(64),
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT DEFAULT 0
);

CREATE TABLE check_task (
  id VARCHAR(64) PRIMARY KEY,
  name VARCHAR(160) NOT NULL,
  object_type VARCHAR(40) NOT NULL,
  object_id VARCHAR(64) NOT NULL,
  start_date DATE NOT NULL,
  end_date DATE NOT NULL,
  data_quality_grade VARCHAR(8),
  score INT,
  grade VARCHAR(8),
  status VARCHAR(40),
  created_by VARCHAR(64),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_by VARCHAR(64),
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT DEFAULT 0
);

CREATE TABLE diagnosis_alert (
  id VARCHAR(64) PRIMARY KEY,
  task_id VARCHAR(64) NOT NULL,
  code VARCHAR(60) NOT NULL,
  type VARCHAR(40) NOT NULL,
  rule_code VARCHAR(40) NOT NULL,
  rule_name VARCHAR(120),
  object_name VARCHAR(120),
  happened_at VARCHAR(40),
  level VARCHAR(40),
  basis VARCHAR(1000),
  suggestion VARCHAR(1000),
  status VARCHAR(40),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE project_suggestion (
  id VARCHAR(64) PRIMARY KEY,
  source_alert_id VARCHAR(64),
  project_name VARCHAR(160) NOT NULL,
  object_name VARCHAR(120),
  project_type VARCHAR(80),
  measure VARCHAR(80),
  investment VARCHAR(40),
  potential VARCHAR(40),
  partner VARCHAR(120),
  mode VARCHAR(80),
  priority VARCHAR(40),
  status VARCHAR(40),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE report_record (
  id VARCHAR(64) PRIMARY KEY,
  task_id VARCHAR(64) NOT NULL,
  title VARCHAR(200) NOT NULL,
  customer_name VARCHAR(120),
  created_at DATE,
  report_json JSON,
  deleted TINYINT DEFAULT 0
);

CREATE TABLE carbon_factor (
  id VARCHAR(64) PRIMARY KEY,
  energy_type VARCHAR(40) NOT NULL,
  unit VARCHAR(40) NOT NULL,
  factor DECIMAL(14,6) NOT NULL,
  factor_unit VARCHAR(80),
  created_by VARCHAR(64),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_by VARCHAR(64),
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT DEFAULT 0
);
