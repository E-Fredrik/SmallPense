create table if not exists public.telegram_links (
    user_id uuid primary key references auth.users(id) on delete cascade,
    chat_id bigint unique,
    username text,
    link_code text,
    code_expires_at timestamptz,
    linked_at timestamptz,
    reminder_channel text not null default 'app' check (reminder_channel in ('app', 'telegram', 'both'))
);

alter table public.telegram_links enable row level security;

create policy "telegram_links_own" on public.telegram_links
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
