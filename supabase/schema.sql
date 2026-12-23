-- DERON ANIME database schema. Run once in Supabase SQL Editor.
create extension if not exists pgcrypto;

create table if not exists public.profiles (
 id uuid primary key references auth.users(id) on delete cascade,
 full_name text not null default 'Anime fan',
 role text not null default 'user' check (role in ('user','admin')),
 avatar_url text,
 created_at timestamptz not null default now(),
 updated_at timestamptz not null default now()
);

create table if not exists public.anime (
 id uuid primary key default gen_random_uuid(),
 title text not null,
 slug text unique,
 description text not null default '',
 release_year int check (release_year between 1900 and 2200),
 rating numeric(3,1) not null default 0 check (rating between 0 and 10),
 genre text[] not null default '{}',
 status text not null default 'Upcoming' check (status in ('Airing','Completed','Upcoming')),
 poster_url text,
 banner_url text,
 featured boolean not null default false,
 published boolean not null default true,
 created_by uuid references auth.users(id) on delete set null,
 created_at timestamptz not null default now(),
 updated_at timestamptz not null default now()
);

create table if not exists public.seasons (
 id uuid primary key default gen_random_uuid(),
 anime_id uuid not null references public.anime(id) on delete cascade,
 season_number int not null check (season_number > 0),
 title text not null default 'Season',
 created_at timestamptz not null default now(),
 unique(anime_id, season_number)
);

create table if not exists public.episodes (
 id uuid primary key default gen_random_uuid(),
 anime_id uuid not null references public.anime(id) on delete cascade,
 season_id uuid references public.seasons(id) on delete cascade,
 episode_number int not null check (episode_number > 0),
 title text not null,
 description text not null default '',
 duration_minutes int check (duration_minutes > 0),
 video_url text,
 subtitle_url text,
 thumbnail_url text,
 published boolean not null default false,
 created_at timestamptz not null default now(),
 unique(anime_id, season_id, episode_number)
);

create table if not exists public.watchlist (
 user_id uuid not null references auth.users(id) on delete cascade,
 anime_id uuid not null references public.anime(id) on delete cascade,
 created_at timestamptz not null default now(),
 primary key(user_id, anime_id)
);

create table if not exists public.watch_history (
 id uuid primary key default gen_random_uuid(),
 user_id uuid not null references auth.users(id) on delete cascade,
 anime_id uuid not null references public.anime(id) on delete cascade,
 episode_id uuid references public.episodes(id) on delete set null,
 progress_seconds int not null default 0 check (progress_seconds >= 0),
 completed boolean not null default false,
 updated_at timestamptz not null default now(),
 unique(user_id, anime_id)
);

create table if not exists public.comments (
 id uuid primary key default gen_random_uuid(),
 anime_id uuid not null references public.anime(id) on delete cascade,
 user_id uuid not null references auth.users(id) on delete cascade,
 body text not null check (char_length(body) between 1 and 2000),
 created_at timestamptz not null default now()
);

create table if not exists public.notifications (
 id uuid primary key default gen_random_uuid(),
 user_id uuid not null references auth.users(id) on delete cascade,
 title text not null,
 body text not null default '',
 read_at timestamptz,
 created_at timestamptz not null default now()
);

create index if not exists anime_published_created_idx on public.anime(published, created_at desc);
create index if not exists anime_genre_idx on public.anime using gin(genre);
create index if not exists episodes_anime_idx on public.episodes(anime_id, season_id, episode_number);
create index if not exists history_user_updated_idx on public.watch_history(user_id, updated_at desc);
create index if not exists comments_anime_created_idx on public.comments(anime_id, created_at desc);
create index if not exists notifications_user_created_idx on public.notifications(user_id, created_at desc);

create or replace function public.is_admin()
returns boolean language sql stable security invoker set search_path = ''
as $$ select exists (select 1 from public.profiles p where p.id = (select auth.uid()) and p.role = 'admin') $$;

create or replace function public.handle_new_user()
returns trigger language plpgsql security definer set search_path = ''
as $$
begin
 insert into public.profiles(id, full_name)
 values(new.id, coalesce(nullif(new.raw_user_meta_data ->> 'full_name',''), 'Anime fan'))
 on conflict (id) do nothing;
 return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created after insert on auth.users
for each row execute procedure public.handle_new_user();

create or replace function public.set_updated_at()
returns trigger language plpgsql set search_path = ''
as $$ begin new.updated_at = now(); return new; end $$;
drop trigger if exists profiles_updated_at on public.profiles;
create trigger profiles_updated_at before update on public.profiles for each row execute procedure public.set_updated_at();
drop trigger if exists anime_updated_at on public.anime;
create trigger anime_updated_at before update on public.anime for each row execute procedure public.set_updated_at();

alter table public.profiles enable row level security;
alter table public.anime enable row level security;
alter table public.seasons enable row level security;
alter table public.episodes enable row level security;
alter table public.watchlist enable row level security;
alter table public.watch_history enable row level security;
alter table public.comments enable row level security;
alter table public.notifications enable row level security;

create policy "Users read own profile" on public.profiles for select to authenticated using ((select auth.uid()) = id);

create policy "Public read published anime" on public.anime for select to anon, authenticated using (published = true or public.is_admin());
create policy "Admins manage anime" on public.anime for all to authenticated using (public.is_admin()) with check (public.is_admin());

create policy "Public read seasons for published anime" on public.seasons for select to anon, authenticated using (exists(select 1 from public.anime a where a.id = anime_id and (a.published = true or public.is_admin())));
create policy "Admins manage seasons" on public.seasons for all to authenticated using (public.is_admin()) with check (public.is_admin());

create policy "Public read published episodes" on public.episodes for select to anon, authenticated using (published = true and exists(select 1 from public.anime a where a.id = anime_id and a.published = true) or public.is_admin());
create policy "Admins manage episodes" on public.episodes for all to authenticated using (public.is_admin()) with check (public.is_admin());

create policy "Users manage own watchlist" on public.watchlist for all to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "Users manage own history" on public.watch_history for all to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "Read comments" on public.comments for select to anon, authenticated using (true);
create policy "Signed-in users create own comments" on public.comments for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "Users delete own comments or admins" on public.comments for delete to authenticated using ((select auth.uid()) = user_id or public.is_admin());
create policy "Users read own notifications" on public.notifications for select to authenticated using ((select auth.uid()) = user_id);
create policy "Users mark own notifications read" on public.notifications for update to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "Admins create notifications" on public.notifications for insert to authenticated with check (public.is_admin());

grant usage on schema public to anon, authenticated;
grant select on public.anime, public.seasons, public.episodes, public.comments to anon, authenticated;
grant select on public.profiles to authenticated;
grant select, insert, update, delete on public.watchlist, public.watch_history to authenticated;
grant insert, delete on public.comments to authenticated;
grant select, update on public.notifications to authenticated;
grant insert on public.notifications to authenticated;
grant insert, update, delete on public.anime, public.seasons, public.episodes, public.profiles to authenticated;

-- After the first admin account signs up and confirms email, promote it:
-- update public.profiles p set role = 'admin'
-- from auth.users u where p.id = u.id and lower(u.email) = lower('YOUR_ADMIN_EMAIL');
