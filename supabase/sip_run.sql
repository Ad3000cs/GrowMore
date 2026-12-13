-- Run once in the Supabase SQL Editor, after sip_duration.sql.

alter table public.sips add column if not exists installments_done integer not null default 0;

alter table public.sips drop constraint if exists sips_status_check;
alter table public.sips add constraint sips_status_check
  check (status in ('active', 'cancelled', 'completed'));

-- New SIPs are due straight away. SIPs created earlier keep their first date.
alter table public.sips alter column next_run_date set default current_date;
update public.sips set start_date = next_run_date
  where installments_done = 0 and next_run_date > start_date;

-- Buys one due installment. The row lock and date check stop it being bought twice.
create or replace function public.run_sip_installment(
  p_sip_id uuid, p_price numeric, p_user_name text
) returns text language plpgsql as $$
declare
  v_sip sips%rowtype;
  v_amount numeric;
  v_quantity numeric;
  v_cost numeric;
  v_balance numeric;
  v_done integer;
begin
  select * into v_sip from sips where id = p_sip_id and user_id = auth.uid() for update;
  if not found or v_sip.status <> 'active' or v_sip.next_run_date > current_date then
    return 'not_due';
  end if;
  if p_price is null or p_price <= 0 then
    raise exception 'Invalid price';
  end if;

  -- Step-up raises the amount once every 12 installments.
  v_amount := v_sip.monthly_amount
    * power(1 + v_sip.step_up_percent / 100, v_sip.installments_done / 12);
  v_quantity := trunc(v_amount / p_price, 4);
  if v_quantity <= 0 then
    return 'too_small';
  end if;
  v_cost := round(v_quantity * p_price, 2);

  select balance into v_balance from wallets where user_id = auth.uid() for update;
  if v_balance is null or v_balance < v_cost then
    return 'insufficient';
  end if;

  update wallets set balance = balance - v_cost where user_id = auth.uid();
  insert into holdings (user_id, user_name, purchase_date, stock_symbol, stock_name, quantity, purchase_price)
  values (auth.uid(), p_user_name, current_date, v_sip.stock_symbol, v_sip.stock_name, v_quantity, p_price);

  v_done := v_sip.installments_done + 1;
  update sips set
    installments_done = v_done,
    next_run_date = (v_sip.start_date + make_interval(months => v_done))::date,
    status = case
      when v_sip.duration_months is not null and v_done >= v_sip.duration_months then 'completed'
      else 'active'
    end
  where id = v_sip.id;

  return 'bought';
end $$;
