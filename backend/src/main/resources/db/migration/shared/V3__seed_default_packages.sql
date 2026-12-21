-- Seed default subscription packages.
-- Required because TenantPackageService defaults new tenants to package_id 'free',
-- and package lookups fail with "Package not found" when the table is empty.
INSERT INTO public.packages
    (package_id, name, price, currency, duration, description,
     message_limit, chatbot_limit, ai_token_limit,
     has_priority_support, has_analytics, has_advanced_analytics,
     has_custom_integrations, has_dedicated_support, has_custom_features,
     has_sla_guarantee, isactive, sort_order, badge)
VALUES
    ('free', 'Free Plan', 0.00, 'VND', '1 month', 'Basic plan for individuals',
     1000, 1, -1,
     FALSE, FALSE, FALSE, FALSE, FALSE, FALSE, FALSE, TRUE, 1, NULL),
    ('pro', 'Pro Plan', 500000.00, 'VND', '1 month', 'Professional plan for small teams',
     10000, 5, -1,
     TRUE, TRUE, FALSE, FALSE, FALSE, FALSE, FALSE, TRUE, 2, 'POPULAR'),
    ('business', 'Business Plan', 2000000.00, 'VND', '1 month', 'Business plan for growing companies',
     50000, 20, -1,
     TRUE, TRUE, TRUE, TRUE, FALSE, FALSE, TRUE, TRUE, 3, 'RECOMMENDED'),
    ('enterprise', 'Enterprise Plan', 10000000.00, 'VND', '1 year', 'Enterprise plan with full features',
     -1, -1, -1,
     TRUE, TRUE, TRUE, TRUE, TRUE, TRUE, TRUE, TRUE, 4, NULL)
ON CONFLICT (package_id) DO NOTHING;
