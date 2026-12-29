-- V60: data scope can be set per role ASSIGNMENT, not only per role.
--
-- Until now the scope lived solely on core_rbac_role.data_scope, so "same job,
-- different branch" needed one cloned role per branch. A user_role row may now
-- carry its own scope; NULL means "inherit the role's default", which is what
-- every existing row gets — no behaviour change for current data.

ALTER TABLE core_rbac_user_role ADD COLUMN IF NOT EXISTS data_scope SMALLINT;

COMMENT ON COLUMN core_rbac_user_role.data_scope IS
    'Per-assignment data scope override (same codes as core_rbac_role.data_scope); NULL = inherit the role default';

-- ============================================
-- Departments of a CUSTOM (5) per-assignment scope.
-- Keyed by (user, role) rather than by the user_role row id: re-assigning roles
-- soft-deletes and re-inserts the user_role rows, so their ids are not stable.
-- ============================================
CREATE TABLE IF NOT EXISTS core_rbac_user_role_dept (
    id          CHAR(26)    PRIMARY KEY,
    tenant_id   VARCHAR(64) NOT NULL,
    user_id     CHAR(26)    NOT NULL,
    role_id     CHAR(26)    NOT NULL,
    dept_id     CHAR(26)    NOT NULL,
    mark        SMALLINT    NOT NULL DEFAULT 1,
    create_user VARCHAR(64),
    update_user VARCHAR(64),
    create_time TIMESTAMPTZ NOT NULL DEFAULT now(),
    update_time TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_core_rbac_user_role_dept
    ON core_rbac_user_role_dept (tenant_id, user_id, role_id, dept_id) WHERE mark = 1;
CREATE INDEX IF NOT EXISTS idx_core_rbac_user_role_dept_dept
    ON core_rbac_user_role_dept (tenant_id, dept_id) WHERE mark = 1;

COMMENT ON TABLE core_rbac_user_role_dept IS
    'Departments of a per-assignment CUSTOM data scope — only consumed when core_rbac_user_role.data_scope = 5';

-- Same guard style as V9: AuthSchemaBootstrap may already have created the table.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_core_rbac_user_role_dept_user') THEN
        ALTER TABLE core_rbac_user_role_dept
          ADD CONSTRAINT fk_core_rbac_user_role_dept_user
              FOREIGN KEY (user_id) REFERENCES core_auth_user(id) ON DELETE RESTRICT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_core_rbac_user_role_dept_role') THEN
        ALTER TABLE core_rbac_user_role_dept
          ADD CONSTRAINT fk_core_rbac_user_role_dept_role
              FOREIGN KEY (role_id) REFERENCES core_rbac_role(id) ON DELETE RESTRICT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_core_rbac_user_role_dept_dept') THEN
        ALTER TABLE core_rbac_user_role_dept
          ADD CONSTRAINT fk_core_rbac_user_role_dept_dept
              FOREIGN KEY (dept_id) REFERENCES core_rbac_dept(id) ON DELETE RESTRICT;
    END IF;
END $$;
