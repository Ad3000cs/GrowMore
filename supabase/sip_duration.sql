-- Run once in the Supabase SQL Editor.
-- Length of the SIP in months. NULL (SIPs created before this) means "until stopped".
alter table public.sips
  add column duration_months integer check (duration_months between 1 and 480);
