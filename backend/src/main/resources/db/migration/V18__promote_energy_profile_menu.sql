UPDATE sys_menu alerts
JOIN sys_menu data_analysis ON data_analysis.code = 'data_analysis' AND data_analysis.deleted = 0
SET alerts.parent_id = data_analysis.id,
    alerts.route_path = '/data-analysis/alerts',
    alerts.sort_order = 6,
    alerts.visible = 1,
    alerts.status_code = 'enabled',
    alerts.updated_at = CURRENT_TIMESTAMP
WHERE alerts.code = 'alerts'
  AND alerts.deleted = 0;

UPDATE sys_menu
SET name = '画像分析',
    route_path = '/profile-analysis/energy-profile',
    visible = 1,
    status_code = 'enabled',
    updated_at = CURRENT_TIMESTAMP
WHERE code = 'profile_analysis'
  AND deleted = 0;

UPDATE sys_menu
SET visible = 0,
    deleted = 1,
    updated_at = CURRENT_TIMESTAMP
WHERE code IN ('building_profile', 'enterprise_profile')
  AND deleted = 0;

UPDATE sys_menu
SET sort_order = 7,
    updated_at = CURRENT_TIMESTAMP
WHERE code = 'data_quality'
  AND deleted = 0;
