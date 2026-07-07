UPDATE sys_menu data_import
JOIN sys_menu basic ON basic.code = 'basic' AND basic.deleted = 0
SET data_import.parent_id = basic.id,
    data_import.route_path = '/basic/data-import',
    data_import.sort_order = 5,
    data_import.visible = 1,
    data_import.status_code = 'enabled',
    data_import.updated_at = CURRENT_TIMESTAMP
WHERE data_import.code = 'data_import'
  AND data_import.deleted = 0;

UPDATE sys_menu
SET sort_order = 6,
    updated_at = CURRENT_TIMESTAMP
WHERE code = 'data_quality'
  AND deleted = 0;
