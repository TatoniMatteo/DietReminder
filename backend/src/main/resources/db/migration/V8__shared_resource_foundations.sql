CREATE TABLE shared_resources (
    id VARCHAR(36) PRIMARY KEY,
    resource_type VARCHAR(16) NOT NULL CHECK (resource_type IN ('DIET', 'SHOPPING_LIST')),
    owner_account_id VARCHAR(255) NOT NULL REFERENCES accounts(id),
    source_local_id BIGINT NOT NULL,
    source_uuid VARCHAR(128),
    revision BIGINT NOT NULL DEFAULT 0,
    acl_revision BIGINT NOT NULL DEFAULT 0,
    created_at BIGINT NOT NULL,
    updated_at BIGINT NOT NULL,
    promoted_at BIGINT,
    deleted_at BIGINT,
    UNIQUE(owner_account_id, resource_type, source_local_id)
);
CREATE TABLE shared_entities (
    id VARCHAR(36) PRIMARY KEY,
    resource_id VARCHAR(36) NOT NULL REFERENCES shared_resources(id),
    entity_type VARCHAR(16) NOT NULL CHECK (entity_type IN ('DIET','MEAL','COURSE','FOOD','SHOPPING_LIST','ITEM','DAY')),
    parent_id VARCHAR(36),
    fields TEXT NOT NULL,
    field_revisions TEXT NOT NULL,
    created_revision BIGINT NOT NULL,
    deleted_revision BIGINT,
    UNIQUE(resource_id, id),
    FOREIGN KEY(resource_id, parent_id) REFERENCES shared_entities(resource_id, id)
);
CREATE INDEX idx_shared_entities_resource ON shared_entities(resource_id);
CREATE TABLE resource_mappings (
    account_id VARCHAR(255) NOT NULL REFERENCES accounts(id),
    entity_type VARCHAR(16) NOT NULL CHECK (entity_type IN ('DIET','MEAL','COURSE','FOOD','SHOPPING_LIST','ITEM','DAY')),
    local_id BIGINT NOT NULL,
    resource_id VARCHAR(36) NOT NULL REFERENCES shared_resources(id),
    global_id VARCHAR(36) NOT NULL,
    PRIMARY KEY(account_id, entity_type, local_id),
    UNIQUE(account_id, global_id),
    FOREIGN KEY(resource_id, global_id) REFERENCES shared_entities(resource_id, id)
);
CREATE TABLE resource_members (
    resource_id VARCHAR(36) NOT NULL REFERENCES shared_resources(id),
    account_id VARCHAR(255) NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    member_role VARCHAR(16) NOT NULL CHECK (member_role IN ('EDITOR', 'VIEWER')),
    inviter_account_id VARCHAR(255) REFERENCES accounts(id) ON DELETE SET NULL,
    joined_at BIGINT NOT NULL,
    PRIMARY KEY(resource_id, account_id)
);
CREATE TABLE resource_preferences (
    resource_id VARCHAR(36) NOT NULL REFERENCES shared_resources(id),
    account_id VARCHAR(255) NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    revision BIGINT NOT NULL,
    payload TEXT NOT NULL,
    PRIMARY KEY(resource_id, account_id)
);
CREATE TABLE personal_meal_preferences (
    resource_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(255) NOT NULL,
    meal_id VARCHAR(36) NOT NULL,
    personal_time_minutes INTEGER CHECK (personal_time_minutes BETWEEN 0 AND 1439),
    notification_enabled BOOLEAN NOT NULL,
    PRIMARY KEY(resource_id, account_id, meal_id),
    FOREIGN KEY(resource_id, account_id) REFERENCES resource_preferences(resource_id, account_id) ON DELETE CASCADE,
    FOREIGN KEY(resource_id, meal_id) REFERENCES shared_entities(resource_id, id)
);
CREATE TABLE resource_invitations (
    id VARCHAR(36) PRIMARY KEY,
    resource_id VARCHAR(36) NOT NULL REFERENCES shared_resources(id),
    invitation_type VARCHAR(8) NOT NULL CHECK (invitation_type IN ('EMAIL', 'LINK')),
    recipient_email VARCHAR(254),
    creator_account_id VARCHAR(255) NOT NULL REFERENCES accounts(id),
    member_role VARCHAR(16) NOT NULL CHECK (member_role IN ('EDITOR', 'VIEWER')),
    token_hash VARCHAR(64) UNIQUE,
    invitation_status VARCHAR(16) NOT NULL CHECK (invitation_status IN ('PENDING','ACCEPTED','REJECTED','REVOKED','EXPIRED')),
    created_at BIGINT NOT NULL,
    updated_at BIGINT NOT NULL,
    expires_at BIGINT NOT NULL
);
CREATE UNIQUE INDEX uk_pending_resource_email ON resource_invitations(resource_id, recipient_email)
    WHERE invitation_status = 'PENDING' AND recipient_email IS NOT NULL;
CREATE TABLE resource_operations (
    resource_id VARCHAR(36) NOT NULL REFERENCES shared_resources(id),
    account_id VARCHAR(255) NOT NULL REFERENCES accounts(id),
    request_id VARCHAR(64) NOT NULL,
    payload_hash VARCHAR(64) NOT NULL,
    result TEXT NOT NULL,
    revision BIGINT NOT NULL,
    PRIMARY KEY(resource_id, account_id, request_id)
);
CREATE TABLE shared_resource_links (
    id VARCHAR(36) PRIMARY KEY,
    from_resource_id VARCHAR(36) REFERENCES shared_resources(id),
    from_account_id VARCHAR(255) NOT NULL REFERENCES accounts(id),
    from_local_list_id BIGINT,
    to_resource_id VARCHAR(36) NOT NULL REFERENCES shared_resources(id),
    CHECK (from_resource_id IS NOT NULL OR from_local_list_id IS NOT NULL),
    UNIQUE(from_account_id, from_local_list_id),
    UNIQUE(from_resource_id)
);
