-- Epic 2.4: Quick reply fields on response templates
-- shortcut: gõ tắt (vd /gia), category: nhóm, scope: BOT|TENANT

ALTER TABLE penny_response_templates
    ADD COLUMN IF NOT EXISTS shortcut varchar(50),
    ADD COLUMN IF NOT EXISTS category varchar(100),
    ADD COLUMN IF NOT EXISTS scope varchar(20) DEFAULT 'BOT';

CREATE INDEX IF NOT EXISTS idx_response_templates_category
    ON penny_response_templates (bot_id, category);
CREATE INDEX IF NOT EXISTS idx_response_templates_shortcut
    ON penny_response_templates (bot_id, shortcut);
