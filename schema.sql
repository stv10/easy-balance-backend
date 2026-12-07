-- Script de creación de tablas para PostgreSQL
-- Basado en las entidades del Backend de Easy Balance (mybalance-v2)

-- 1. Tabla de Usuarios (users)
CREATE TABLE IF NOT EXISTS users (
    id UUID PRIMARY KEY,
    username VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    email VARCHAR(255) UNIQUE,
    role VARCHAR(50) NOT NULL DEFAULT 'USER', -- Valores de Enum: ADMIN, USER
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    email_alerts_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

-- 2. Tabla de Invitaciones de Usuario (user_invitation)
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

-- 3. Tabla de Cuentas (Account)
CREATE TABLE IF NOT EXISTS account (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL,
    balance NUMERIC(38, 2) NOT NULL
);

-- 4. Tabla de Configuración de Presupuestos (BudgetConfig), una por usuario
CREATE TABLE IF NOT EXISTS budget_config (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    total_amount NUMERIC(38, 2) NOT NULL,
    vida_percentage INTEGER NOT NULL,
    ocio_percentage INTEGER NOT NULL,
    inversion_percentage INTEGER NOT NULL
);

-- 5. Tabla de Etiquetas (Tag), nombre único por usuario
CREATE TABLE IF NOT EXISTS tag (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL,
    icon VARCHAR(255) NOT NULL DEFAULT 'HelpCircle',
    color VARCHAR(50) NOT NULL DEFAULT '#3b82f6',
    CONSTRAINT tag_user_id_name_key UNIQUE (user_id, name)
);

-- 6. Tabla de Gastos Fijos Maestros (FixedExpense)
CREATE TABLE IF NOT EXISTS fixed_expense (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    description VARCHAR(255) NOT NULL,
    amount NUMERIC(38, 2) NOT NULL,
    category VARCHAR(255) NOT NULL, -- Valores de Enum: VIDA, OCIO, INVERSION
    due_day INTEGER NOT NULL,
    tag_id UUID REFERENCES tag(id) ON DELETE SET NULL
);

-- 7. Tabla de Gastos Variables / Registros de Gastos (Expense)
CREATE TABLE IF NOT EXISTS expense (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    description VARCHAR(255) NOT NULL,
    amount NUMERIC(38, 2) NOT NULL,
    category VARCHAR(255) NOT NULL, -- Valores de Enum: VIDA, OCIO, INVERSION
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    account_id UUID,
    fixed_expense_id UUID,
    tag_id UUID REFERENCES tag(id) ON DELETE SET NULL
);

-- 8. Tabla de Historial Mensual de Gastos Fijos (MonthlyFixedExpense)
CREATE TABLE IF NOT EXISTS monthly_fixed_expense (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    year_month VARCHAR(255) NOT NULL, -- Ej: "2026-08"
    description VARCHAR(255) NOT NULL,
    amount NUMERIC(38, 2) NOT NULL,
    category VARCHAR(255) NOT NULL, -- Valores de Enum: VIDA, OCIO, INVERSION
    due_day INTEGER NOT NULL,
    tag_id UUID REFERENCES tag(id) ON DELETE SET NULL
);

-- 9. Tabla de Configuración Mensual de Presupuesto (MonthlyBudgetConfig), una por usuario y mes
CREATE TABLE IF NOT EXISTS monthly_budget_config (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    year_month VARCHAR(255) NOT NULL,
    total_amount NUMERIC(38, 2) NOT NULL,
    vida_percentage INTEGER NOT NULL,
    ocio_percentage INTEGER NOT NULL,
    inversion_percentage INTEGER NOT NULL,
    CONSTRAINT monthly_budget_config_user_id_year_month_key UNIQUE (user_id, year_month)
);

-- Índices por usuario
CREATE INDEX IF NOT EXISTS idx_account_user_id ON account(user_id);
CREATE INDEX IF NOT EXISTS idx_tag_user_id ON tag(user_id);
CREATE INDEX IF NOT EXISTS idx_fixed_expense_user_id ON fixed_expense(user_id);
CREATE INDEX IF NOT EXISTS idx_expense_user_id_created_at ON expense(user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_monthly_fixed_expense_user_id_year_month ON monthly_fixed_expense(user_id, year_month);
CREATE INDEX IF NOT EXISTS idx_monthly_budget_config_user_id ON monthly_budget_config(user_id);
