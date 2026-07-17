UPDATE sys_menu
SET sort_order = sort_order + 1,
    updated_at = CURRENT_TIMESTAMP
WHERE deleted = 0
  AND parent_id IS NULL
  AND sort_order >= 2
  AND NOT EXISTS (
    SELECT 1
    FROM (SELECT id FROM sys_menu WHERE code = 'ai_consult' AND deleted = 0) existing_ai_consult
  );

INSERT INTO sys_menu (code, name, parent_id, route_path, component_path, icon, sort_order, visible, status_code, remark)
SELECT 'ai_consult', 'AI咨询', NULL, '/ai-consult', 'views/ai/AiConsult.vue', 'ChatDotRound', 2, 1, 'enabled', 'AI自然语言数据咨询'
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu WHERE code = 'ai_consult'
);

UPDATE sys_menu
SET name = 'AI咨询',
    parent_id = NULL,
    route_path = '/ai-consult',
    component_path = 'views/ai/AiConsult.vue',
    icon = 'ChatDotRound',
    sort_order = 2,
    visible = 1,
    status_code = 'enabled',
    deleted = 0,
    updated_at = CURRENT_TIMESTAMP
WHERE code = 'ai_consult';

INSERT INTO sys_role_menu (role_id, menu_id, remark)
SELECT r.id, m.id, 'AI咨询菜单授权'
FROM sys_role r
JOIN sys_menu m ON m.code = 'ai_consult' AND m.deleted = 0
WHERE r.deleted = 0
  AND r.name IN ('系统管理员', '项目经理')
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm
    WHERE rm.role_id = r.id AND rm.menu_id = m.id
  );

UPDATE sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id AND r.deleted = 0
JOIN sys_menu m ON m.id = rm.menu_id AND m.code = 'ai_consult'
SET rm.deleted = 0,
    rm.updated_at = CURRENT_TIMESTAMP
WHERE r.name IN ('系统管理员', '项目经理');
