create or replace function public.is_deron_admin()
returns boolean
language sql
stable
security definer
set search_path = public
return exists (
  select 1 from public.profiles
  where id = auth.uid() and role = 'admin'
);

drop policy if exists "profile self or admin read" on public.profiles;
create policy "profile self or admin read" on public.profiles
for select to authenticated
using (id = auth.uid() or public.is_deron_admin());

drop policy if exists "app config admin update" on public.app_config;
create policy "app config admin update" on public.app_config
for update to authenticated
using (public.is_deron_admin())
with check (public.is_deron_admin());

drop policy if exists "admin notification insert" on public.notifications;
create policy "admin notification insert" on public.notifications
for insert to authenticated
with check (public.is_deron_admin() and created_by = auth.uid());

drop policy if exists "admin manages exercise translations" on public.exercise_translations;
create policy "admin manages exercise translations" on public.exercise_translations
for all to authenticated
using (public.is_deron_admin())
with check (public.is_deron_admin());
