-- Grow More: base database. On a new Supabase project, run these in the SQL Editor in order:
--   1. schema.sql (this file)   2. settings.sql   3. sip_duration.sql   4. sip_run.sql

-- ---------------- Tables ----------------

create table public.holdings (
  id             uuid primary key default gen_random_uuid(),
  user_id        uuid not null default auth.uid() references auth.users(id) on delete cascade,
  user_name      text not null,
  purchase_date  date not null default current_date,
  stock_symbol   text not null,
  stock_name     text not null,
  quantity       numeric not null check (quantity > 0),
  purchase_price numeric not null check (purchase_price >= 0)
);

create table public.wallets (
  user_id uuid primary key default auth.uid() references auth.users(id) on delete cascade,
  balance numeric not null default 0 check (balance >= 0)
);

create table public.sips (
  id              uuid primary key default gen_random_uuid(),
  user_id         uuid not null default auth.uid() references auth.users(id) on delete cascade,
  stock_symbol    text not null,
  stock_name      text not null,
  monthly_amount  numeric not null check (monthly_amount > 0),
  step_up_percent numeric not null default 0 check (step_up_percent between 0 and 100),
  start_date      date not null default current_date,
  next_run_date   date not null default (current_date + interval '1 month')::date,
  status          text not null default 'active' check (status in ('active', 'cancelled')),
  created_at      timestamptz not null default now()
);

-- ---------------- Row Level Security: each user sees only their own rows ----------------

alter table public.holdings enable row level security;
alter table public.wallets  enable row level security;
alter table public.sips     enable row level security;

create policy "own holdings" on public.holdings
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy "own wallet" on public.wallets
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy "own sips" on public.sips
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------- Trades and wallet: each runs as a single transaction ----------------

create or replace function public.buy_stock(
  p_symbol text, p_name text, p_quantity numeric, p_price numeric, p_user_name text
) returns void language plpgsql as $$
declare
  v_total numeric := p_quantity * p_price;
  v_balance numeric;
begin
  if p_quantity <= 0 or p_price <= 0 then
    raise exception 'Invalid quantity or price';
  end if;

  select balance into v_balance from wallets where user_id = auth.uid() for update;
  if v_balance is null or v_balance < v_total then
    raise exception 'Insufficient wallet balance';
  end if;

  update wallets set balance = balance - v_total where user_id = auth.uid();

  insert into holdings (user_id, user_name, purchase_date, stock_symbol, stock_name, quantity, purchase_price)
  values (auth.uid(), p_user_name, current_date, upper(p_symbol), p_name, p_quantity, p_price);
end $$;

-- Sells the oldest shares first, removing purchases that are sold completely.
create or replace function public.sell_stock(
  p_symbol text, p_quantity numeric, p_price numeric
) returns void language plpgsql as $$
declare
  v_symbol text := upper(p_symbol);
  v_owned numeric;
  v_remaining numeric := p_quantity;
  r record;
begin
  if p_quantity <= 0 or p_price <= 0 then
    raise exception 'Invalid quantity or price';
  end if;

  select coalesce(sum(quantity), 0) into v_owned
  from holdings where user_id = auth.uid() and stock_symbol = v_symbol;

  if p_quantity > v_owned then
    raise exception 'You only own % shares of %', v_owned, v_symbol;
  end if;

  for r in
    select id, quantity from holdings
    where user_id = auth.uid() and stock_symbol = v_symbol
    order by purchase_date, id
    for update
  loop
    exit when v_remaining <= 0;
    if r.quantity <= v_remaining then
      delete from holdings where id = r.id;
      v_remaining := v_remaining - r.quantity;
    else
      update holdings set quantity = quantity - v_remaining where id = r.id;
      v_remaining := 0;
    end if;
  end loop;

  insert into wallets (user_id, balance) values (auth.uid(), p_quantity * p_price)
  on conflict (user_id) do update set balance = wallets.balance + excluded.balance;
end $$;

create or replace function public.deposit_money(p_amount numeric)
returns void language plpgsql as $$
begin
  if p_amount is null or p_amount <= 0 then
    raise exception 'Amount must be greater than zero';
  end if;

  insert into wallets (user_id, balance) values (auth.uid(), p_amount)
  on conflict (user_id) do update set balance = wallets.balance + excluded.balance;
end $$;

create or replace function public.withdraw_money(p_amount numeric)
returns void language plpgsql as $$
declare
  v_balance numeric;
begin
  if p_amount is null or p_amount <= 0 then
    raise exception 'Amount must be greater than zero';
  end if;

  select balance into v_balance from wallets where user_id = auth.uid() for update;
  if v_balance is null or v_balance < p_amount then
    raise exception 'Insufficient wallet balance';
  end if;

  update wallets set balance = balance - p_amount where user_id = auth.uid();
end $$;
