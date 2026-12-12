-- Run once in the Supabase SQL Editor (needed by the Settings screen).

create table public.user_settings (
  user_id       uuid primary key default auth.uid() references auth.users(id) on delete cascade,
  display_name  text not null default '',
  currency      text not null default 'USD' check (currency in ('USD', 'INR', 'EUR', 'GBP')),
  hide_balances boolean not null default false
);

alter table public.user_settings enable row level security;

create policy "own settings" on public.user_settings
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- Clears the signed-in user's mock holdings and SIPs, and restores a $2,500 wallet.
create or replace function public.reset_demo_data()
returns void language plpgsql as $$
begin
  delete from holdings where user_id = auth.uid();
  delete from sips where user_id = auth.uid();
  insert into wallets (user_id, balance) values (auth.uid(), 2500)
  on conflict (user_id) do update set balance = excluded.balance;
end $$;
