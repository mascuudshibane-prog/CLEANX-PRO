-- DERON cloud backend: profiles, workout sync, notifications and remote app control.
create extension if not exists pgcrypto;

create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  display_name text not null default '',
  role text not null default 'user' check (role in ('user','admin')),
  preferred_language text not null default 'en' check (preferred_language in ('en','so','ar')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);



create table if not exists public.app_config (
  id integer primary key default 1 check (id = 1),
  maintenance_enabled boolean not null default false,
  maintenance_message jsonb not null default '{"en":"DERON is temporarily unavailable for maintenance.","so":"DERON si ku meel gaar ah ayuu u xiran yahay dayactir.","ar":"DERON غير متاح مؤقتًا للصيانة."}'::jsonb,
  minimum_version_code integer not null default 1,
  updated_at timestamptz not null default now(),
  updated_by uuid references auth.users(id)
);
insert into public.app_config(id) values (1) on conflict (id) do nothing;

create table if not exists public.user_devices (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  fcm_token text not null unique,
  platform text not null default 'android',
  updated_at timestamptz not null default now()
);

create table if not exists public.notifications (
  id uuid primary key default gen_random_uuid(),
  user_id uuid references auth.users(id) on delete cascade,
  title jsonb not null,
  body jsonb not null,
  data jsonb not null default '{}'::jsonb,
  created_by uuid references auth.users(id),
  created_at timestamptz not null default now()
);

create table if not exists public.notification_reads (
  notification_id uuid not null references public.notifications(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  read_at timestamptz not null default now(),
  primary key(notification_id,user_id)
);

create table if not exists public.workout_sessions (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  title text not null,
  duration_minutes integer not null default 0 check(duration_minutes between 0 and 1440),
  completed_at timestamptz not null default now(),
  client_record_id text
);
create unique index if not exists workout_sessions_client_record_idx
  on public.workout_sessions(user_id,client_record_id) where client_record_id is not null;

create table if not exists public.workout_set_logs (
  id uuid primary key default gen_random_uuid(),
  session_id uuid not null references public.workout_sessions(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  exercise_key text not null,
  set_number integer not null check(set_number between 1 and 100),
  reps integer not null check(reps between 0 and 1000),
  weight_kg numeric(7,2) not null default 0 check(weight_kg between 0 and 2000),
  created_at timestamptz not null default now()
);

create table if not exists public.user_progress (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  metric text not null check(metric in ('weight_kg','waist_cm','water_ml')),
  value numeric(9,2) not null check(value >= 0),
  recorded_at timestamptz not null default now()
);

create table if not exists public.exercise_translations (
  exercise_key text primary key,
  name_en text not null,
  name_so text not null,
  name_ar text not null,
  instructions_en jsonb not null default '[]'::jsonb,
  instructions_so jsonb not null default '[]'::jsonb,
  instructions_ar jsonb not null default '[]'::jsonb,
  updated_at timestamptz not null default now()
);

alter table public.profiles enable row level security;
alter table public.app_config enable row level security;
alter table public.user_devices enable row level security;
alter table public.notifications enable row level security;
alter table public.notification_reads enable row level security;
alter table public.workout_sessions enable row level security;
alter table public.workout_set_logs enable row level security;
alter table public.user_progress enable row level security;
alter table public.exercise_translations enable row level security;

drop policy if exists "profile self or admin read" on public.profiles;
create policy "profile self or admin read" on public.profiles for select to authenticated using(id=auth.uid() or exists(select 1 from public.profiles p where p.id=auth.uid() and p.role='admin'));
drop policy if exists "profile self update" on public.profiles;
create policy "profile self update" on public.profiles for update to authenticated using(id=auth.uid()) with check(id=auth.uid() and role='user');
drop policy if exists "profile create self" on public.profiles;
create policy "profile create self" on public.profiles for insert to authenticated with check(id=auth.uid() and role='user');

drop policy if exists "app config readable" on public.app_config;
create policy "app config readable" on public.app_config for select to anon,authenticated using(true);
drop policy if exists "app config admin update" on public.app_config;
create policy "app config admin update" on public.app_config for update to authenticated using(exists(select 1 from public.profiles p where p.id=auth.uid() and p.role='admin')) with check(exists(select 1 from public.profiles p where p.id=auth.uid() and p.role='admin'));

drop policy if exists "devices self manage" on public.user_devices;
create policy "devices self manage" on public.user_devices for all to authenticated using(user_id=auth.uid()) with check(user_id=auth.uid());

drop policy if exists "notifications visible to target" on public.notifications;
create policy "notifications visible to target" on public.notifications for select to authenticated using(user_id is null or user_id=auth.uid() or exists(select 1 from public.profiles p where p.id=auth.uid() and p.role='admin'));
drop policy if exists "admin notification insert" on public.notifications;
create policy "admin notification insert" on public.notifications for insert to authenticated with check(exists(select 1 from public.profiles p where p.id=auth.uid() and p.role='admin') and created_by=auth.uid());

drop policy if exists "notification reads self" on public.notification_reads;
create policy "notification reads self" on public.notification_reads for all to authenticated using(user_id=auth.uid()) with check(user_id=auth.uid());

drop policy if exists "workouts own or admin" on public.workout_sessions;
create policy "workouts own or admin" on public.workout_sessions for all to authenticated using(user_id=auth.uid() or exists(select 1 from public.profiles p where p.id=auth.uid() and p.role='admin')) with check(user_id=auth.uid() or exists(select 1 from public.profiles p where p.id=auth.uid() and p.role='admin'));
drop policy if exists "sets own or admin" on public.workout_set_logs;
create policy "sets own or admin" on public.workout_set_logs for all to authenticated using(user_id=auth.uid() or exists(select 1 from public.profiles p where p.id=auth.uid() and p.role='admin')) with check(user_id=auth.uid() or exists(select 1 from public.profiles p where p.id=auth.uid() and p.role='admin'));
drop policy if exists "progress own or admin" on public.user_progress;
create policy "progress own or admin" on public.user_progress for all to authenticated using(user_id=auth.uid() or exists(select 1 from public.profiles p where p.id=auth.uid() and p.role='admin')) with check(user_id=auth.uid() or exists(select 1 from public.profiles p where p.id=auth.uid() and p.role='admin'));

drop policy if exists "exercise translations readable" on public.exercise_translations;
create policy "exercise translations readable" on public.exercise_translations for select to anon,authenticated using(true);
drop policy if exists "admin manages exercise translations" on public.exercise_translations;
create policy "admin manages exercise translations" on public.exercise_translations for all to authenticated using(exists(select 1 from public.profiles p where p.id=auth.uid() and p.role='admin')) with check(exists(select 1 from public.profiles p where p.id=auth.uid() and p.role='admin'));

grant select on public.app_config, public.exercise_translations to anon,authenticated;
grant select,insert,update on public.profiles to authenticated;
grant select,insert,update,delete on public.user_devices, public.notification_reads to authenticated;
grant select,insert on public.notifications to authenticated;
grant select,insert,update,delete on public.workout_sessions, public.workout_set_logs, public.user_progress to authenticated;
grant select,insert,update,delete on public.exercise_translations to authenticated;
