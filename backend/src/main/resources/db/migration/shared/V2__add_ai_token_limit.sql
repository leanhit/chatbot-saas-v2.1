-- Epic 3.4: AI token limit stored in the shared package catalog

ALTER TABLE packages
    ADD COLUMN IF NOT EXISTS ai_token_limit integer NOT NULL DEFAULT -1;
