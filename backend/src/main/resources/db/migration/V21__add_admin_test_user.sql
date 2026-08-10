SET @v21_admin_role_id := (
    SELECT r.id
    FROM sys_role r
    WHERE r.code = 'admin'
      AND r.deleted = 0
      AND r.status_code = 'enabled'
    LIMIT 1
);

SET @v21_role_check_sql := IF(
    @v21_admin_role_id IS NULL,
    'SELECT __v21_admin_role_missing_guard__ FROM sys_role LIMIT 1',
    'SELECT 1'
);
PREPARE v21_role_check FROM @v21_role_check_sql;
EXECUTE v21_role_check;
DEALLOCATE PREPARE v21_role_check;

SET @v21_admin_exists := (
    SELECT COUNT(*)
    FROM sys_user u
    WHERE u.username = 'AdminTest'
);

INSERT INTO sys_user (username, password_hash, real_name, status_code, remark)
SELECT 'AdminTest', 'zk1008611', '测试管理员', 'enabled', '系统测试管理员账号'
WHERE @v21_admin_exists = 0;

SET @v21_admin_user_id := (
    SELECT u.id
    FROM sys_user u
    WHERE u.username = 'AdminTest'
    LIMIT 1
);

INSERT INTO sys_user_role (user_id, role_id, remark)
SELECT @v21_admin_user_id, @v21_admin_role_id, '系统测试管理员账号角色'
WHERE @v21_admin_exists = 0
  AND NOT EXISTS (
      SELECT 1
      FROM sys_user_role ur
      WHERE ur.user_id = @v21_admin_user_id
        AND ur.role_id = @v21_admin_role_id
  );
