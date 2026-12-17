-- PowerTracker schema.
--
-- The app talks to this directly, so ownership is enforced here by row level security rather than
-- in the client. Anything that changes a balance goes through a function, so a token or a usage
-- reading is saved together with its balance change or not at all.

create schema if not exists private;

-- Tables ------------------------------------------------------------------------------------------

create table public.profiles (
  id uuid primary key references auth.users on delete cascade,
  email text,
  full_name text,
  created_at timestamptz not null default now()
);

create table public.user_settings (
  user_id uuid primary key default auth.uid() references public.profiles on delete cascade,
  notifications_enabled boolean not null default false,
  alert_threshold double precision not null default 10 check (alert_threshold >= 0),
  backup_enabled boolean not null default false
);

create table public.meters (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references public.profiles on delete cascade,
  name text not null check (btrim(name) <> ''),
  meter_number text not null check (btrim(meter_number) <> ''),
  type text not null check (type in ('Prepaid', 'Postpaid')),
  balance_kwh numeric(12, 4) not null default 0 check (balance_kwh >= 0),
  balance_ghs numeric(12, 4) not null default 0 check (balance_ghs >= 0),
  -- Usage has been taken off the balance up to this moment
  usage_synced_at timestamptz not null default now(),
  created_at timestamptz not null default now(),
  -- Per user, so people who share a meter can each track it
  unique (user_id, meter_number)
);

create table public.tokens (
  id uuid primary key default gen_random_uuid(),
  meter_id uuid not null references public.meters on delete cascade,
  token_code text not null check (btrim(token_code) <> ''),
  amount numeric(12, 2) not null check (amount >= 0),
  units numeric(12, 4) not null check (units > 0),
  purchase_date date not null,
  created_at timestamptz not null default now()
);

-- A token can only be loaded once, however its digits are spaced
create unique index tokens_meter_code_key
  on public.tokens (meter_id, regexp_replace(token_code, '\s', '', 'g'));
create index tokens_meter_date_idx on public.tokens (meter_id, purchase_date desc);

create table public.usage_logs (
  id uuid primary key default gen_random_uuid(),
  meter_id uuid not null references public.meters on delete cascade,
  usage_kwh numeric(12, 4) not null check (usage_kwh > 0),
  logged_at timestamptz not null default now()
);

create index usage_logs_meter_time_idx on public.usage_logs (meter_id, logged_at desc);

create table public.device_tokens (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references public.profiles on delete cascade,
  fcm_token text not null,
  platform text not null,
  created_at timestamptz not null default now(),
  unique (user_id, fcm_token)
);

-- Usage by hour. A month is at most about 720 rows, which fits in one API response.
create view public.usage_hourly with (security_invoker = true) as
  select meter_id, date_trunc('hour', logged_at) as logged_at, sum(usage_kwh) as usage_kwh
  from public.usage_logs
  group by 1, 2;

-- Row level security ------------------------------------------------------------------------------

alter table public.profiles enable row level security;
alter table public.user_settings enable row level security;
alter table public.meters enable row level security;
alter table public.tokens enable row level security;
alter table public.usage_logs enable row level security;
alter table public.device_tokens enable row level security;

create policy "Own profile: read" on public.profiles
  for select to authenticated using (id = (select auth.uid()));
create policy "Own profile: update" on public.profiles
  for update to authenticated using (id = (select auth.uid())) with check (id = (select auth.uid()));

create policy "Own settings" on public.user_settings
  for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create policy "Own meters" on public.meters
  for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create policy "Own device tokens" on public.device_tokens
  for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create policy "Tokens of own meters" on public.tokens
  for all to authenticated
  using (meter_id in (select id from public.meters where user_id = (select auth.uid())))
  with check (meter_id in (select id from public.meters where user_id = (select auth.uid())));

create policy "Usage of own meters" on public.usage_logs
  for all to authenticated
  using (meter_id in (select id from public.meters where user_id = (select auth.uid())))
  with check (meter_id in (select id from public.meters where user_id = (select auth.uid())));

-- Functions ---------------------------------------------------------------------------------------

-- Takes simulated usage (0.25 kWh an hour) off the balance for the time since the last sync.
-- Does nothing if less than p_min_interval has passed. Runs as the caller, so row level security
-- limits it to their own meters.
create function public.sync_meter_usage(
  p_meter_id uuid,
  p_min_interval interval default '3 minutes'
) returns public.meters
language plpgsql security invoker set search_path = ''
as $$
declare
  v_meter public.meters;
  v_now timestamptz;
  v_used numeric(12, 4);
begin
  -- Locked so that two devices syncing at once can't charge the same hours twice
  select * into v_meter from public.meters where id = p_meter_id for update;
  if not found then
    raise exception 'Meter not found' using errcode = 'P0002';
  end if;

  v_now := clock_timestamp();
  if v_now - v_meter.usage_synced_at < p_min_interval then
    return v_meter;
  end if;

  v_used := least(
    v_meter.balance_kwh,
    extract(epoch from v_now - v_meter.usage_synced_at) / 3600 * 0.25
  );

  if v_used > 0 then
    insert into public.usage_logs (meter_id, usage_kwh, logged_at)
    values (p_meter_id, v_used, v_now);
  end if;

  update public.meters
  set balance_kwh = balance_kwh - v_used,
      balance_ghs = case
        when v_used >= balance_kwh then 0
        else balance_ghs * (1 - v_used / balance_kwh)
      end,
      usage_synced_at = v_now
  where id = p_meter_id
  returning * into v_meter;

  return v_meter;
end;
$$;

-- Saves a token and adds it to the balance. Usage is settled against the old balance first, so a
-- top-up is never charged for hours when the meter was empty.
create function public.add_token(
  p_meter_id uuid,
  p_token_code text,
  p_amount numeric,
  p_units numeric,
  p_purchase_date date
) returns public.meters
language plpgsql security invoker set search_path = ''
as $$
declare
  v_meter public.meters;
begin
  perform public.sync_meter_usage(p_meter_id, '0');

  insert into public.tokens (meter_id, token_code, amount, units, purchase_date)
  values (p_meter_id, btrim(p_token_code), p_amount, p_units, p_purchase_date);

  update public.meters
  set balance_kwh = balance_kwh + p_units,
      balance_ghs = balance_ghs + p_amount
  where id = p_meter_id
  returning * into v_meter;

  return v_meter;
end;
$$;

-- Every new account gets a profile and default settings.
create function private.handle_new_user() returns trigger
language plpgsql security definer set search_path = ''
as $$
begin
  insert into public.profiles (id, email, full_name)
  values (new.id, new.email, new.raw_user_meta_data ->> 'full_name');
  insert into public.user_settings (user_id) values (new.id);
  return new;
end;
$$;

create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function private.handle_new_user();

-- Grants ------------------------------------------------------------------------------------------
-- Nothing is available without logging in.

revoke all on all tables in schema public from anon, authenticated;
revoke all on all functions in schema public from public, anon, authenticated;
revoke all on all functions in schema private from public, anon, authenticated;

grant select, update (full_name) on public.profiles to authenticated;
grant select, insert, update on public.user_settings to authenticated;
grant select, insert, update, delete on public.meters to authenticated;
grant select, insert, delete on public.tokens, public.usage_logs to authenticated;
grant select, insert, update, delete on public.device_tokens to authenticated;
grant select on public.usage_hourly to authenticated;
grant execute on function public.sync_meter_usage, public.add_token to authenticated;

grant select, insert, update, delete on all tables in schema public to service_role;
grant execute on all functions in schema public to service_role;
