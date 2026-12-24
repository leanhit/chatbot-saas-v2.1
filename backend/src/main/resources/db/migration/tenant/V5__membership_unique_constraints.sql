-- Keep one join request per tenant/user pair.
DELETE FROM tenant_join_requests
WHERE id NOT IN (
    SELECT MIN(id)
    FROM tenant_join_requests
    GROUP BY tenant_id, user_id
);

ALTER TABLE tenant_join_requests
    ADD CONSTRAINT uk_tenant_join_request_tenant_user UNIQUE (tenant_id, user_id);

-- Keep one invitation per unique token.
DELETE FROM tenant_invitations
WHERE id NOT IN (
    SELECT MIN(id)
    FROM tenant_invitations
    GROUP BY token
);

CREATE UNIQUE INDEX uk_tenant_invitations_token ON tenant_invitations(token);
