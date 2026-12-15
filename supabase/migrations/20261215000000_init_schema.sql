create table if not exists public.profiles (
    user_id uuid primary key references auth.users(id) on delete cascade,
    payday_day integer not null default 25 check (payday_day between 1 and 28),
    monthly_income bigint not null default 0 check (monthly_income >= 0),
    estimated_daily_spend bigint not null default 50000 check (estimated_daily_spend >= 0),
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
    source text not null check (source in ('manual', 'notification', 'whatsapp')),
    occurred_on date not null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    deleted boolean not null default false
);

create table if not exists public.savings_goals (
    id text not null,
    user_id uuid not null references auth.users(id) on delete cascade,
    kind text not null check (kind in ('target', 'emergency')),
    target_amount bigint not null default 0 check (target_amount >= 0),
    saved_amount bigint not null default 0 check (saved_amount >= 0),
    due_on date,
    primary key (user_id, id)
);

create table if not exists public.whatsapp_links (
    user_id uuid primary key references auth.users(id) on delete cascade,
    phone_number text unique,
    link_code text,
    code_expires_at timestamptz,
    linked_at timestamptz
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
alter table public.whatsapp_links enable row level security;
alter table public.forecast_snapshots enable row level security;

create policy "profiles_own" on public.profiles
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

create policy "categories_own" on public.categories
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

create policy "transactions_own" on public.transactions
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

create policy "savings_goals_own" on public.savings_goals
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

create policy "whatsapp_links_own" on public.whatsapp_links
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

create policy "forecast_snapshots_own" on public.forecast_snapshots
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
