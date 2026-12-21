-- Add channel (connection) limit per package.
-- -1 = unlimited. Enforced when creating Facebook/social/marketplace channel connections.
ALTER TABLE public.packages ADD COLUMN IF NOT EXISTS channel_limit integer NOT NULL DEFAULT -1;

UPDATE public.packages SET channel_limit = 1       WHERE package_id = 'free';
UPDATE public.packages SET channel_limit = 5       WHERE package_id = 'pro';
UPDATE public.packages SET channel_limit = 20      WHERE package_id = 'business';
UPDATE public.packages SET channel_limit = -1      WHERE package_id = 'enterprise';
