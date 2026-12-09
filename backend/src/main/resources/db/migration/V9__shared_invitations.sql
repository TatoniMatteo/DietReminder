ALTER TABLE resource_invitations ADD COLUMN accepted_by VARCHAR(255) REFERENCES accounts(id) ON DELETE SET NULL;
ALTER TABLE resource_invitations ADD COLUMN delivery VARCHAR(16) NOT NULL DEFAULT 'NOT_REQUIRED'
    CHECK (delivery IN ('NOT_REQUIRED','QUEUED','SENT','FAILED'));
CREATE TABLE invitation_requests (
    account_id VARCHAR(255) NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    request_id VARCHAR(64) NOT NULL,
    payload_hash VARCHAR(64) NOT NULL,
    invitation_id VARCHAR(36) NOT NULL REFERENCES resource_invitations(id) ON DELETE CASCADE,
    action VARCHAR(8) NOT NULL CHECK (action IN ('CREATE','ACCEPT')),
    PRIMARY KEY(account_id, request_id)
);
CREATE INDEX idx_resource_invitations_creator ON resource_invitations(creator_account_id, resource_id);
-- Deleted resources keep their identities/tombstones, without retaining an account.
ALTER TABLE shared_resources ALTER COLUMN owner_account_id DROP NOT NULL;
ALTER TABLE shared_resources DROP CONSTRAINT shared_resources_owner_account_id_fkey;
ALTER TABLE shared_resources ADD FOREIGN KEY(owner_account_id) REFERENCES accounts(id) ON DELETE SET NULL;
ALTER TABLE shared_resources ADD CONSTRAINT deleted_resource_without_owner CHECK (owner_account_id IS NOT NULL OR deleted_at IS NOT NULL);
