SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS operation_log;
DROP TABLE IF EXISTS project_followup;
DROP TABLE IF EXISTS project_suggestion;
DROP TABLE IF EXISTS report_section;
DROP TABLE IF EXISTS report_record;
DROP TABLE IF EXISTS energy_profile_conclusion;
DROP TABLE IF EXISTS energy_profile_metric;
DROP TABLE IF EXISTS energy_profile;
DROP TABLE IF EXISTS diagnosis_alert;
DROP TABLE IF EXISTS check_rule_hit;
DROP TABLE IF EXISTS check_result;
DROP TABLE IF EXISTS check_task;
DROP TABLE IF EXISTS diagnosis_rule;
DROP TABLE IF EXISTS data_quality_issue;
DROP TABLE IF EXISTS data_quality_check;
DROP TABLE IF EXISTS enterprise_production_data;
DROP TABLE IF EXISTS energy_monthly_stat;
DROP TABLE IF EXISTS energy_daily_stat;
DROP TABLE IF EXISTS energy_data;
DROP TABLE IF EXISTS import_error;
DROP TABLE IF EXISTS import_record;
DROP TABLE IF EXISTS measure_point;
DROP TABLE IF EXISTS device;
DROP TABLE IF EXISTS enterprise;
DROP TABLE IF EXISTS building;
DROP TABLE IF EXISTS customer;
DROP TABLE IF EXISTS carbon_factor;
DROP TABLE IF EXISTS file_resource;
DROP TABLE IF EXISTS sys_role_menu;
DROP TABLE IF EXISTS sys_menu;
DROP TABLE IF EXISTS sys_user_role;
DROP TABLE IF EXISTS sys_role;
DROP TABLE IF EXISTS sys_user;
DROP TABLE IF EXISTS dict_item;
DROP TABLE IF EXISTS dict_type;
DROP TABLE IF EXISTS energy_monthly_data;
DROP TABLE IF EXISTS energy_hourly_data;

SET FOREIGN_KEY_CHECKS = 1;

CREATE TABLE dict_type (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(80) NOT NULL UNIQUE,
  name VARCHAR(120) NOT NULL,
  status_code VARCHAR(30) NOT NULL DEFAULT 'enabled',
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE dict_item (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  dict_type_id BIGINT NOT NULL,
  code VARCHAR(80) NOT NULL,
  name VARCHAR(120) NOT NULL,
  sort_order INT NOT NULL DEFAULT 0,
  status_code VARCHAR(30) NOT NULL DEFAULT 'enabled',
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  UNIQUE KEY uk_dict_item_type_code (dict_type_id, code),
  CONSTRAINT fk_dict_item_type FOREIGN KEY (dict_type_id) REFERENCES dict_type(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sys_user (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(50) NOT NULL UNIQUE,
  password_hash VARCHAR(120) NOT NULL,
  real_name VARCHAR(80),
  phone VARCHAR(50),
  email VARCHAR(120),
  customer_id BIGINT NULL,
  status_code VARCHAR(30) NOT NULL DEFAULT 'enabled',
  last_login_at DATETIME NULL,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sys_role (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(80) NOT NULL UNIQUE,
  name VARCHAR(120) NOT NULL,
  status_code VARCHAR(30) NOT NULL DEFAULT 'enabled',
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sys_user_role (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  role_id BIGINT NOT NULL,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  UNIQUE KEY uk_user_role (user_id, role_id),
  CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES sys_user(id),
  CONSTRAINT fk_user_role_role FOREIGN KEY (role_id) REFERENCES sys_role(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sys_menu (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(80) NOT NULL UNIQUE,
  name VARCHAR(120) NOT NULL,
  parent_id BIGINT NULL,
  route_path VARCHAR(160),
  component_path VARCHAR(200),
  icon VARCHAR(80),
  sort_order INT NOT NULL DEFAULT 0,
  visible TINYINT NOT NULL DEFAULT 1,
  status_code VARCHAR(30) NOT NULL DEFAULT 'enabled',
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_sys_menu_parent FOREIGN KEY (parent_id) REFERENCES sys_menu(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sys_role_menu (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  role_id BIGINT NOT NULL,
  menu_id BIGINT NOT NULL,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  UNIQUE KEY uk_role_menu (role_id, menu_id),
  CONSTRAINT fk_role_menu_role FOREIGN KEY (role_id) REFERENCES sys_role(id),
  CONSTRAINT fk_role_menu_menu FOREIGN KEY (menu_id) REFERENCES sys_menu(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE file_resource (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  file_name VARCHAR(180) NOT NULL,
  original_name VARCHAR(180) NOT NULL,
  file_type VARCHAR(50),
  file_size BIGINT,
  storage_path VARCHAR(500) NOT NULL,
  business_type_code VARCHAR(50),
  uploader_id BIGINT NULL,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_file_uploader FOREIGN KEY (uploader_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE customer (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(120) NOT NULL,
  type_code VARCHAR(50) NOT NULL,
  region_province VARCHAR(80),
  region_city VARCHAR(80),
  region_district VARCHAR(80),
  address VARCHAR(200),
  contact_name VARCHAR(80),
  contact_phone VARCHAR(50),
  contact_email VARCHAR(120),
  service_stage_code VARCHAR(50),
  cooperation_mode_code VARCHAR(50),
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  KEY idx_customer_type (type_code),
  KEY idx_customer_stage (service_stage_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE building (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  customer_id BIGINT NOT NULL,
  name VARCHAR(120) NOT NULL,
  type_code VARCHAR(50),
  area DECIMAL(14,2),
  floors INT,
  user_count INT,
  open_time VARCHAR(80),
  ac_type_code VARCHAR(50),
  lighting_type_code VARCHAR(50),
  has_sub_metering TINYINT NOT NULL DEFAULT 0,
  has_water_meter TINYINT NOT NULL DEFAULT 0,
  longitude DECIMAL(10,6),
  latitude DECIMAL(10,6),
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  KEY idx_building_customer (customer_id),
  CONSTRAINT fk_building_customer FOREIGN KEY (customer_id) REFERENCES customer(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE enterprise (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  customer_id BIGINT NOT NULL,
  name VARCHAR(160) NOT NULL,
  industry_code VARCHAR(50),
  product VARCHAR(160),
  output_value DECIMAL(16,2),
  output_amount DECIMAL(16,2),
  output_unit VARCHAR(50),
  area DECIMAL(14,2),
  employee_count INT,
  energy_types VARCHAR(300),
  key_devices VARCHAR(500),
  is_key_energy_user TINYINT NOT NULL DEFAULT 0,
  has_carbon_service_demand TINYINT NOT NULL DEFAULT 0,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  KEY idx_enterprise_customer (customer_id),
  CONSTRAINT fk_enterprise_customer FOREIGN KEY (customer_id) REFERENCES customer(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE sys_user
  ADD CONSTRAINT fk_sys_user_customer FOREIGN KEY (customer_id) REFERENCES customer(id);

CREATE TABLE device (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(80) NOT NULL UNIQUE,
  name VARCHAR(180) NOT NULL,
  type_code VARCHAR(50),
  object_type VARCHAR(30) NOT NULL,
  building_id BIGINT NULL,
  enterprise_id BIGINT NULL,
  location VARCHAR(160),
  communication_code VARCHAR(50),
  online_status_code VARCHAR(50),
  manufacturer VARCHAR(120),
  model VARCHAR(120),
  install_date DATE,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CHECK (
    (object_type = 'building' AND building_id IS NOT NULL AND enterprise_id IS NULL)
    OR (object_type = 'enterprise' AND enterprise_id IS NOT NULL AND building_id IS NULL)
  ),
  KEY idx_device_building (building_id),
  KEY idx_device_enterprise (enterprise_id),
  CONSTRAINT fk_device_building FOREIGN KEY (building_id) REFERENCES building(id),
  CONSTRAINT fk_device_enterprise FOREIGN KEY (enterprise_id) REFERENCES enterprise(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE measure_point (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(80) NOT NULL,
  name VARCHAR(180) NOT NULL,
  device_id BIGINT NOT NULL,
  data_type_code VARCHAR(50),
  unit VARCHAR(50),
  energy_type_code VARCHAR(50),
  point_usage_code VARCHAR(50),
  is_analysis_enabled TINYINT NOT NULL DEFAULT 1,
  is_check_enabled TINYINT NOT NULL DEFAULT 1,
  collect_frequency VARCHAR(50),
  sort_order INT NOT NULL DEFAULT 0,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  UNIQUE KEY uk_measure_point_code (code),
  KEY idx_measure_point_device (device_id),
  CONSTRAINT fk_measure_point_device FOREIGN KEY (device_id) REFERENCES device(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE import_record (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  batch_no VARCHAR(80) NOT NULL UNIQUE,
  file_name VARCHAR(180) NOT NULL,
  import_type_code VARCHAR(50),
  object_type VARCHAR(30),
  building_id BIGINT NULL,
  enterprise_id BIGINT NULL,
  file_resource_id BIGINT NULL,
  total_rows INT NOT NULL DEFAULT 0,
  success_rows INT NOT NULL DEFAULT 0,
  failed_rows INT NOT NULL DEFAULT 0,
  status_code VARCHAR(50),
  started_at DATETIME,
  finished_at DATETIME,
  operator_id BIGINT NULL,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_import_building FOREIGN KEY (building_id) REFERENCES building(id),
  CONSTRAINT fk_import_enterprise FOREIGN KEY (enterprise_id) REFERENCES enterprise(id),
  CONSTRAINT fk_import_file FOREIGN KEY (file_resource_id) REFERENCES file_resource(id),
  CONSTRAINT fk_import_operator FOREIGN KEY (operator_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE import_error (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  import_record_id BIGINT NOT NULL,
  row_no INT,
  field_name VARCHAR(120),
  raw_value VARCHAR(500),
  error_type_code VARCHAR(50),
  error_message VARCHAR(500),
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_import_error_record FOREIGN KEY (import_record_id) REFERENCES import_record(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE energy_data (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  measure_point_id BIGINT NOT NULL,
  object_type VARCHAR(30) NOT NULL,
  building_id BIGINT NULL,
  enterprise_id BIGINT NULL,
  data_time DATETIME NOT NULL,
  data_value DECIMAL(18,4) NOT NULL,
  unit VARCHAR(50),
  energy_type_code VARCHAR(50),
  granularity_code VARCHAR(30) NOT NULL,
  source_code VARCHAR(50),
  import_record_id BIGINT NULL,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  UNIQUE KEY uk_energy_point_time_grain (measure_point_id, data_time, granularity_code),
  KEY idx_energy_object_time (object_type, building_id, enterprise_id, data_time),
  KEY idx_energy_type_time (energy_type_code, data_time),
  CONSTRAINT fk_energy_point FOREIGN KEY (measure_point_id) REFERENCES measure_point(id),
  CONSTRAINT fk_energy_building FOREIGN KEY (building_id) REFERENCES building(id),
  CONSTRAINT fk_energy_enterprise FOREIGN KEY (enterprise_id) REFERENCES enterprise(id),
  CONSTRAINT fk_energy_import FOREIGN KEY (import_record_id) REFERENCES import_record(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE energy_daily_stat (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  object_type VARCHAR(30) NOT NULL,
  building_id BIGINT NULL,
  enterprise_id BIGINT NULL,
  stat_date DATE NOT NULL,
  electricity DECIMAL(18,2) DEFAULT 0,
  water DECIMAL(18,2) DEFAULT 0,
  gas DECIMAL(18,2) DEFAULT 0,
  heat DECIMAL(18,2) DEFAULT 0,
  cold DECIMAL(18,2) DEFAULT 0,
  steam DECIMAL(18,2) DEFAULT 0,
  compressed_air DECIMAL(18,2) DEFAULT 0,
  carbon DECIMAL(18,2) DEFAULT 0,
  energy_cost DECIMAL(18,2) DEFAULT 0,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  UNIQUE KEY uk_daily_object_date (object_type, building_id, enterprise_id, stat_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE energy_monthly_stat (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  object_type VARCHAR(30) NOT NULL,
  building_id BIGINT NULL,
  enterprise_id BIGINT NULL,
  stat_month CHAR(7) NOT NULL,
  electricity DECIMAL(18,2) DEFAULT 0,
  water DECIMAL(18,2) DEFAULT 0,
  gas DECIMAL(18,2) DEFAULT 0,
  heat DECIMAL(18,2) DEFAULT 0,
  cold DECIMAL(18,2) DEFAULT 0,
  steam DECIMAL(18,2) DEFAULT 0,
  compressed_air DECIMAL(18,2) DEFAULT 0,
  carbon DECIMAL(18,2) DEFAULT 0,
  energy_cost DECIMAL(18,2) DEFAULT 0,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  UNIQUE KEY uk_monthly_object_month (object_type, building_id, enterprise_id, stat_month)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE enterprise_production_data (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  enterprise_id BIGINT NOT NULL,
  stat_month CHAR(7) NOT NULL,
  output_value DECIMAL(18,2),
  output_amount DECIMAL(18,2),
  output_unit VARCHAR(50),
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  UNIQUE KEY uk_enterprise_production_month (enterprise_id, stat_month),
  CONSTRAINT fk_production_enterprise FOREIGN KEY (enterprise_id) REFERENCES enterprise(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE data_quality_check (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  check_no VARCHAR(80) NOT NULL UNIQUE,
  import_record_id BIGINT NULL,
  object_type VARCHAR(30),
  building_id BIGINT NULL,
  enterprise_id BIGINT NULL,
  score INT,
  grade_code VARCHAR(20),
  status_code VARCHAR(50),
  checked_at DATETIME,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_quality_import FOREIGN KEY (import_record_id) REFERENCES import_record(id),
  CONSTRAINT fk_quality_building FOREIGN KEY (building_id) REFERENCES building(id),
  CONSTRAINT fk_quality_enterprise FOREIGN KEY (enterprise_id) REFERENCES enterprise(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE data_quality_issue (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  quality_check_id BIGINT NOT NULL,
  issue_code VARCHAR(80) NOT NULL,
  issue_type_code VARCHAR(50),
  measure_point_id BIGINT NULL,
  data_time DATETIME NULL,
  severity_code VARCHAR(50),
  basis VARCHAR(500),
  suggestion VARCHAR(500),
  status_code VARCHAR(50),
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_quality_issue_check FOREIGN KEY (quality_check_id) REFERENCES data_quality_check(id),
  CONSTRAINT fk_quality_issue_point FOREIGN KEY (measure_point_id) REFERENCES measure_point(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE diagnosis_rule (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(30) NOT NULL UNIQUE,
  name VARCHAR(120) NOT NULL,
  category_code VARCHAR(50),
  object_scope_code VARCHAR(50),
  energy_type_code VARCHAR(50),
  logic_text VARCHAR(500),
  threshold_value DECIMAL(14,4),
  threshold_unit VARCHAR(50),
  enabled TINYINT NOT NULL DEFAULT 1,
  severity_code VARCHAR(50),
  suggestion_template VARCHAR(500),
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE check_task (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  task_no VARCHAR(80) NOT NULL UNIQUE,
  name VARCHAR(180) NOT NULL,
  object_type VARCHAR(30) NOT NULL,
  building_id BIGINT NULL,
  enterprise_id BIGINT NULL,
  start_date DATE,
  end_date DATE,
  quality_check_id BIGINT NULL,
  status_code VARCHAR(50),
  score INT,
  grade_code VARCHAR(20),
  started_at DATETIME,
  finished_at DATETIME,
  creator_id BIGINT NULL,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_task_building FOREIGN KEY (building_id) REFERENCES building(id),
  CONSTRAINT fk_task_enterprise FOREIGN KEY (enterprise_id) REFERENCES enterprise(id),
  CONSTRAINT fk_task_quality FOREIGN KEY (quality_check_id) REFERENCES data_quality_check(id),
  CONSTRAINT fk_task_creator FOREIGN KEY (creator_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE check_result (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  check_task_id BIGINT NOT NULL UNIQUE,
  score INT,
  grade_code VARCHAR(20),
  quality_grade_code VARCHAR(20),
  summary VARCHAR(1000),
  generated_at DATETIME,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_result_task FOREIGN KEY (check_task_id) REFERENCES check_task(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE check_rule_hit (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  check_task_id BIGINT NOT NULL,
  rule_id BIGINT NOT NULL,
  measure_point_id BIGINT NULL,
  hit_time DATETIME,
  hit_value DECIMAL(18,4),
  threshold_value DECIMAL(18,4),
  basis VARCHAR(500),
  severity_code VARCHAR(50),
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_hit_task FOREIGN KEY (check_task_id) REFERENCES check_task(id),
  CONSTRAINT fk_hit_rule FOREIGN KEY (rule_id) REFERENCES diagnosis_rule(id),
  CONSTRAINT fk_hit_point FOREIGN KEY (measure_point_id) REFERENCES measure_point(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE diagnosis_alert (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  alert_no VARCHAR(80) NOT NULL UNIQUE,
  check_task_id BIGINT NOT NULL,
  rule_id BIGINT NULL,
  object_type VARCHAR(30) NOT NULL,
  building_id BIGINT NULL,
  enterprise_id BIGINT NULL,
  device_id BIGINT NULL,
  measure_point_id BIGINT NULL,
  alert_type_code VARCHAR(50),
  occurred_at DATETIME,
  severity_code VARCHAR(50),
  basis VARCHAR(500),
  suggestion VARCHAR(500),
  status_code VARCHAR(50),
  confirmed_by BIGINT NULL,
  confirmed_at DATETIME NULL,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_alert_task FOREIGN KEY (check_task_id) REFERENCES check_task(id),
  CONSTRAINT fk_alert_rule FOREIGN KEY (rule_id) REFERENCES diagnosis_rule(id),
  CONSTRAINT fk_alert_building FOREIGN KEY (building_id) REFERENCES building(id),
  CONSTRAINT fk_alert_enterprise FOREIGN KEY (enterprise_id) REFERENCES enterprise(id),
  CONSTRAINT fk_alert_device FOREIGN KEY (device_id) REFERENCES device(id),
  CONSTRAINT fk_alert_point FOREIGN KEY (measure_point_id) REFERENCES measure_point(id),
  CONSTRAINT fk_alert_confirmed_by FOREIGN KEY (confirmed_by) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE energy_profile (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  profile_no VARCHAR(80) NOT NULL UNIQUE,
  object_type VARCHAR(30) NOT NULL,
  building_id BIGINT NULL,
  enterprise_id BIGINT NULL,
  stat_start_date DATE,
  stat_end_date DATE,
  score INT,
  grade_code VARCHAR(20),
  quality_grade_code VARCHAR(20),
  annual_electricity DECIMAL(18,2),
  annual_water DECIMAL(18,2),
  annual_gas DECIMAL(18,2),
  annual_carbon DECIMAL(18,2),
  night_ratio DECIMAL(8,2),
  weekend_ratio DECIMAL(8,2),
  conclusion VARCHAR(1000),
  generated_at DATETIME,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  UNIQUE KEY uk_profile_object_period (object_type, building_id, enterprise_id, stat_start_date, stat_end_date),
  CONSTRAINT fk_profile_building FOREIGN KEY (building_id) REFERENCES building(id),
  CONSTRAINT fk_profile_enterprise FOREIGN KEY (enterprise_id) REFERENCES enterprise(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE energy_profile_metric (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  profile_id BIGINT NOT NULL,
  metric_code VARCHAR(80),
  metric_name VARCHAR(120),
  metric_value DECIMAL(18,4),
  unit VARCHAR(50),
  benchmark_value DECIMAL(18,4),
  status_code VARCHAR(50),
  sort_order INT NOT NULL DEFAULT 0,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_profile_metric_profile FOREIGN KEY (profile_id) REFERENCES energy_profile(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE energy_profile_conclusion (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  profile_id BIGINT NOT NULL,
  conclusion_type_code VARCHAR(50),
  content VARCHAR(800),
  severity_code VARCHAR(50),
  sort_order INT NOT NULL DEFAULT 0,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_profile_conclusion_profile FOREIGN KEY (profile_id) REFERENCES energy_profile(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE report_record (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  report_no VARCHAR(80) NOT NULL UNIQUE,
  name VARCHAR(180) NOT NULL,
  type_code VARCHAR(80),
  check_task_id BIGINT NULL,
  object_type VARCHAR(30),
  building_id BIGINT NULL,
  enterprise_id BIGINT NULL,
  engineer_id BIGINT NULL,
  status_code VARCHAR(50),
  conclusion VARCHAR(1000),
  file_resource_id BIGINT NULL,
  generated_at DATETIME,
  reviewed_at DATETIME,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_report_task FOREIGN KEY (check_task_id) REFERENCES check_task(id),
  CONSTRAINT fk_report_building FOREIGN KEY (building_id) REFERENCES building(id),
  CONSTRAINT fk_report_enterprise FOREIGN KEY (enterprise_id) REFERENCES enterprise(id),
  CONSTRAINT fk_report_engineer FOREIGN KEY (engineer_id) REFERENCES sys_user(id),
  CONSTRAINT fk_report_file FOREIGN KEY (file_resource_id) REFERENCES file_resource(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE report_section (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  report_id BIGINT NOT NULL,
  section_code VARCHAR(80),
  title VARCHAR(160),
  content TEXT,
  sort_order INT NOT NULL DEFAULT 0,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_report_section_report FOREIGN KEY (report_id) REFERENCES report_record(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE project_suggestion (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  project_no VARCHAR(80) NOT NULL UNIQUE,
  name VARCHAR(200) NOT NULL,
  source_alert_id BIGINT NULL,
  check_task_id BIGINT NULL,
  object_type VARCHAR(30),
  building_id BIGINT NULL,
  enterprise_id BIGINT NULL,
  project_type_code VARCHAR(80),
  measure_code VARCHAR(80),
  investment_level_code VARCHAR(50),
  saving_potential_code VARCHAR(50),
  estimated_saving DECIMAL(18,2),
  estimated_saving_unit VARCHAR(50),
  estimated_rate DECIMAL(8,2),
  payback_period DECIMAL(8,2),
  partner VARCHAR(120),
  service_mode_code VARCHAR(80),
  priority_code VARCHAR(50),
  status_code VARCHAR(50),
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_project_alert FOREIGN KEY (source_alert_id) REFERENCES diagnosis_alert(id),
  CONSTRAINT fk_project_task FOREIGN KEY (check_task_id) REFERENCES check_task(id),
  CONSTRAINT fk_project_building FOREIGN KEY (building_id) REFERENCES building(id),
  CONSTRAINT fk_project_enterprise FOREIGN KEY (enterprise_id) REFERENCES enterprise(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE project_followup (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  project_id BIGINT NOT NULL,
  stage_code VARCHAR(50),
  content VARCHAR(800),
  followup_by BIGINT NULL,
  followup_at DATETIME,
  next_action VARCHAR(500),
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_followup_project FOREIGN KEY (project_id) REFERENCES project_suggestion(id),
  CONSTRAINT fk_followup_user FOREIGN KEY (followup_by) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE carbon_factor (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  energy_type_code VARCHAR(50) NOT NULL,
  factor_value DECIMAL(14,6),
  factor_unit VARCHAR(80),
  region_code VARCHAR(80),
  source VARCHAR(160),
  effective_date DATE,
  expiry_date DATE,
  status_code VARCHAR(50),
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE operation_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NULL,
  module_name VARCHAR(120),
  action_name VARCHAR(120),
  business_id BIGINT NULL,
  request_method VARCHAR(20),
  request_path VARCHAR(240),
  request_body TEXT,
  ip_address VARCHAR(80),
  operated_at DATETIME,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  remark VARCHAR(500) NULL,
  CONSTRAINT fk_operation_user FOREIGN KEY (user_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
