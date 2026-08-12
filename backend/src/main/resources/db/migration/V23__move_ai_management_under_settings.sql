-- Move AI management into System Settings. The four functional views remain
-- tabs inside AiManagement.vue instead of separate sidebar entries.
UPDATE sys_menu ai
JOIN sys_menu settings ON settings.code = 'settings' AND settings.deleted = 0
SET ai.parent_id = settings.id,
    ai.sort_order = 6
WHERE ai.code = 'ai_management' AND ai.deleted = 0;

UPDATE sys_menu
SET visible = 0
WHERE code IN ('ai_audit_logs', 'ai_content_review', 'ai_sensitive_rules', 'ai_feedback')
  AND deleted = 0;
