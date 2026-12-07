-- Migración: multi-usuario. Aísla los datos por usuario.
-- Todos los datos existentes se asignan al usuario ADMIN (hay exactamente uno).
-- Requiere que la tabla users tenga al menos una fila (el admin inicial).

BEGIN;

-- 1. Nuevas columnas en users
ALTER TABLE users ADD COLUMN IF NOT EXISTS email VARCHAR(255);
ALTER TABLE users ADD COLUMN IF NOT EXISTS role VARCHAR(50) NOT NULL DEFAULT 'USER';
ALTER TABLE users ADD COLUMN IF NOT EXISTS enabled BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS email_alerts_enabled BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW();

CREATE UNIQUE INDEX IF NOT EXISTS users_email_key ON users(email);

-- 2. El usuario existente pasa a ser ADMIN (solo si todavía no hay ningún ADMIN,
--    así re-ejecutar el script nunca promueve a otros usuarios)
UPDATE users SET role = 'ADMIN'
WHERE id = (SELECT id FROM users ORDER BY created_at, username LIMIT 1)
  AND NOT EXISTS (SELECT 1 FROM users WHERE role = 'ADMIN');
-- UPDATE users SET email = 'you@example.com' WHERE role = 'ADMIN';

-- 3. Tabla de invitaciones
CREATE TABLE IF NOT EXISTS user_invitation (
    id UUID PRIMARY KEY,
    email VARCHAR(255) NOT NULL,
    token VARCHAR(255) NOT NULL UNIQUE,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    used_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    email_sent_at TIMESTAMP WITHOUT TIME ZONE,
    invited_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL
);
ALTER TABLE user_invitation ADD COLUMN IF NOT EXISTS email_sent_at TIMESTAMP WITHOUT TIME ZONE;

-- 4. user_id nullable en las tablas de dominio
ALTER TABLE account ADD COLUMN IF NOT EXISTS user_id UUID;
ALTER TABLE budget_config ADD COLUMN IF NOT EXISTS user_id UUID;
ALTER TABLE tag ADD COLUMN IF NOT EXISTS user_id UUID;
ALTER TABLE fixed_expense ADD COLUMN IF NOT EXISTS user_id UUID;
ALTER TABLE expense ADD COLUMN IF NOT EXISTS user_id UUID;
ALTER TABLE monthly_fixed_expense ADD COLUMN IF NOT EXISTS user_id UUID;
ALTER TABLE monthly_budget_config ADD COLUMN IF NOT EXISTS user_id UUID;

-- 5. Backfill con el admin
UPDATE account SET user_id = (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY username LIMIT 1) WHERE user_id IS NULL;
UPDATE budget_config SET user_id = (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY username LIMIT 1) WHERE user_id IS NULL;
UPDATE tag SET user_id = (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY username LIMIT 1) WHERE user_id IS NULL;
UPDATE fixed_expense SET user_id = (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY username LIMIT 1) WHERE user_id IS NULL;
UPDATE expense SET user_id = (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY username LIMIT 1) WHERE user_id IS NULL;
UPDATE monthly_fixed_expense SET user_id = (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY username LIMIT 1) WHERE user_id IS NULL;
UPDATE monthly_budget_config SET user_id = (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY username LIMIT 1) WHERE user_id IS NULL;

-- 6. NOT NULL + FK (ON DELETE CASCADE)
ALTER TABLE account ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE budget_config ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE tag ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE fixed_expense ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE expense ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE monthly_fixed_expense ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE monthly_budget_config ALTER COLUMN user_id SET NOT NULL;

ALTER TABLE account DROP CONSTRAINT IF EXISTS account_user_id_fkey;
ALTER TABLE account ADD CONSTRAINT account_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;
ALTER TABLE budget_config DROP CONSTRAINT IF EXISTS budget_config_user_id_fkey;
ALTER TABLE budget_config ADD CONSTRAINT budget_config_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;
ALTER TABLE tag DROP CONSTRAINT IF EXISTS tag_user_id_fkey;
ALTER TABLE tag ADD CONSTRAINT tag_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;
ALTER TABLE fixed_expense DROP CONSTRAINT IF EXISTS fixed_expense_user_id_fkey;
ALTER TABLE fixed_expense ADD CONSTRAINT fixed_expense_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;
ALTER TABLE expense DROP CONSTRAINT IF EXISTS expense_user_id_fkey;
ALTER TABLE expense ADD CONSTRAINT expense_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;
ALTER TABLE monthly_fixed_expense DROP CONSTRAINT IF EXISTS monthly_fixed_expense_user_id_fkey;
ALTER TABLE monthly_fixed_expense ADD CONSTRAINT monthly_fixed_expense_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;
ALTER TABLE monthly_budget_config DROP CONSTRAINT IF EXISTS monthly_budget_config_user_id_fkey;
ALTER TABLE monthly_budget_config ADD CONSTRAINT monthly_budget_config_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;

-- 7. Unicidad por usuario
-- Elimina cualquier UNIQUE de una sola columna sobre tag(name) y monthly_budget_config(year_month),
-- sin importar su nombre (puede haber sido generado por Hibernate en lugar de Postgres).
DO $$
DECLARE c RECORD;
BEGIN
  FOR c IN
    SELECT con.conrelid::regclass AS tbl, con.conname
    FROM pg_constraint con
    JOIN pg_attribute att ON att.attrelid = con.conrelid AND att.attnum = con.conkey[1]
    WHERE con.contype = 'u'
      AND array_length(con.conkey, 1) = 1
      AND ((con.conrelid = 'tag'::regclass AND att.attname = 'name')
        OR (con.conrelid = 'monthly_budget_config'::regclass AND att.attname = 'year_month'))
  LOOP
    EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I', c.tbl, c.conname);
  END LOOP;
END $$;

ALTER TABLE tag DROP CONSTRAINT IF EXISTS tag_user_id_name_key;
ALTER TABLE tag ADD CONSTRAINT tag_user_id_name_key UNIQUE (user_id, name);

ALTER TABLE monthly_budget_config DROP CONSTRAINT IF EXISTS monthly_budget_config_user_id_year_month_key;
ALTER TABLE monthly_budget_config ADD CONSTRAINT monthly_budget_config_user_id_year_month_key UNIQUE (user_id, year_month);

ALTER TABLE budget_config DROP CONSTRAINT IF EXISTS budget_config_user_id_key;
ALTER TABLE budget_config ADD CONSTRAINT budget_config_user_id_key UNIQUE (user_id);

-- 8. Índices
CREATE INDEX IF NOT EXISTS idx_account_user_id ON account(user_id);
CREATE INDEX IF NOT EXISTS idx_tag_user_id ON tag(user_id);
CREATE INDEX IF NOT EXISTS idx_fixed_expense_user_id ON fixed_expense(user_id);
CREATE INDEX IF NOT EXISTS idx_expense_user_id_created_at ON expense(user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_monthly_fixed_expense_user_id_year_month ON monthly_fixed_expense(user_id, year_month);
CREATE INDEX IF NOT EXISTS idx_monthly_budget_config_user_id ON monthly_budget_config(user_id);

COMMIT;
