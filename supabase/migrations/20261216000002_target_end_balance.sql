alter table public.profiles
    add column if not exists target_end_balance bigint not null default 0 check (target_end_balance >= 0);
