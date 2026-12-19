create table if not exists public.profiles (
    user_id uuid primary key references auth.users(id) on delete cascade,
    payday_day integer not null default 25 check (payday_day between 1 and 28),
    monthly_income bigint not null default 0 check (monthly_income >= 0),
    estimated_daily_spend bigint not null default 50000 check (estimated_daily_spend >= 0),
    target_end_balance bigint not null default 0 check (target_end_balance >= 0),
    created_at timestamptz not null default now()
);

create table if not exists public.categories (
    id text not null,
    user_id uuid not null references auth.users(id) on delete cascade,
    name text not null,
    is_fixed boolean not null default false,
    floor_per_day bigint not null default 0 check (floor_per_day >= 0),
    primary key (user_id, id)
);

create table if not exists public.transactions (
    id uuid primary key,
    user_id uuid not null references auth.users(id) on delete cascade,
    amount bigint not null check (amount > 0),
    category_id text not null,
    merchant text not null,
    source text not null check (source in ('manual', 'notification', 'telegram')),
    occurred_on date not null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    deleted boolean not null default false
);

create index if not exists idx_transactions_user_occurred_on
    on public.transactions (user_id, occurred_on desc);

create index if not exists idx_transactions_user_updated_at
    on public.transactions (user_id, updated_at desc);

create table if not exists public.savings_goals (
    id text not null,
    user_id uuid not null references auth.users(id) on delete cascade,
    kind text not null check (kind in ('target', 'emergency')),
    target_amount bigint not null default 0 check (target_amount >= 0),
    saved_amount bigint not null default 0 check (saved_amount >= 0),
    due_on date,
    primary key (user_id, id)
);

create table if not exists public.telegram_links (
    user_id uuid primary key references auth.users(id) on delete cascade,
    chat_id bigint unique,
    username text,
    link_code text,
    code_expires_at timestamptz,
    linked_at timestamptz,
    reminder_channel text not null default 'app' check (reminder_channel in ('app', 'telegram', 'both'))
);

create table if not exists public.forecast_snapshots (
    user_id uuid primary key references auth.users(id) on delete cascade,
    run_out_on date not null,
    payday_on date not null,
    projected_spend bigint not null,
    low_confidence boolean not null default false,
    computed_at timestamptz not null default now()
);

alter table public.profiles enable row level security;
alter table public.categories enable row level security;
alter table public.transactions enable row level security;
alter table public.savings_goals enable row level security;
alter table public.telegram_links enable row level security;
alter table public.forecast_snapshots enable row level security;

drop policy if exists "profiles_own" on public.profiles;
create policy "profiles_own" on public.profiles
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

drop policy if exists "categories_own" on public.categories;
create policy "categories_own" on public.categories
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

drop policy if exists "transactions_own" on public.transactions;
create policy "transactions_own" on public.transactions
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

drop policy if exists "savings_goals_own" on public.savings_goals;
create policy "savings_goals_own" on public.savings_goals
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

drop policy if exists "telegram_links_own" on public.telegram_links;
drop policy if exists "telegram_links_select_own" on public.telegram_links;
drop policy if exists "telegram_links_update_own" on public.telegram_links;
create policy "telegram_links_select_own" on public.telegram_links
    for select using (auth.uid() = user_id);
create policy "telegram_links_update_own" on public.telegram_links
    for update using (auth.uid() = user_id) with check (auth.uid() = user_id);

revoke insert, update, delete on public.telegram_links from authenticated;
grant update (reminder_channel) on public.telegram_links to authenticated;

drop policy if exists "forecast_snapshots_own" on public.forecast_snapshots;
create policy "forecast_snapshots_own" on public.forecast_snapshots
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
