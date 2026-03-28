create table if not exists rules (
    id uuid primary key,
    user_id uuid not null references users(id) on delete cascade,
    condition_json text not null,
    action_json text not null,
    is_active boolean not null default true,
    priority int not null default 100,
    created_at timestamp not null,
    updated_at timestamp not null
);

create index if not exists idx_rules_user_active_priority
    on rules(user_id, is_active, priority);

create table if not exists account_members (
    id uuid primary key,
    account_id uuid not null references accounts(id) on delete cascade,
    user_id uuid not null references users(id) on delete cascade,
    role varchar(20) not null,
    invited_by uuid references users(id),
    created_at timestamp not null,
    updated_at timestamp not null,
    unique (account_id, user_id)
);

create index if not exists idx_account_members_user
    on account_members(user_id);
