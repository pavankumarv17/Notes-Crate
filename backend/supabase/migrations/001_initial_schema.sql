create extension if not exists pgcrypto;

create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  display_name text,
  role text not null default 'student' check (role in ('student','moderator','admin')),
  created_at timestamptz not null default now()
);

create table if not exists public.resources (
  id uuid primary key default gen_random_uuid(),
  title text not null check (char_length(title) between 2 and 120),
  description text not null default '',
  category text not null default 'Other',
  file_name text not null,
  storage_path text not null unique,
  uploader_id uuid not null references auth.users(id) on delete cascade,
  status text not null default 'pending' check (status in ('pending','approved','rejected')),
  created_at timestamptz not null default now(),
  reviewed_at timestamptz,
  reviewed_by uuid references auth.users(id)
);

create table if not exists public.resource_requests (
  id uuid primary key default gen_random_uuid(),
  title text not null check (char_length(title) between 2 and 120),
  details text not null default '',
  requester_id uuid not null references auth.users(id) on delete cascade,
  status text not null default 'open' check (status in ('open','fulfilled','closed')),
  created_at timestamptz not null default now()
);

create or replace function public.is_moderator()
returns boolean language sql stable security definer set search_path = public
as $$ select exists(select 1 from public.profiles where id = auth.uid() and role in ('moderator','admin')); $$;

create or replace function public.handle_new_user()
returns trigger language plpgsql security definer set search_path = public
as $$ begin insert into public.profiles(id, display_name) values(new.id, coalesce(new.raw_user_meta_data->>'display_name','')); return new; end; $$;
drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created after insert on auth.users for each row execute procedure public.handle_new_user();

alter table public.profiles enable row level security;
alter table public.resources enable row level security;
alter table public.resource_requests enable row level security;

drop policy if exists "profiles readable by signed-in users" on public.profiles;
create policy "profiles readable by signed-in users" on public.profiles for select to authenticated using (true);
drop policy if exists "users update own profile" on public.profiles;
create policy "users update own profile" on public.profiles for update to authenticated using (id=auth.uid()) with check (id=auth.uid() and role='student');

drop policy if exists "approved resources visible" on public.resources;
create policy "approved resources visible" on public.resources for select to authenticated using (status='approved' or uploader_id=auth.uid() or public.is_moderator());
drop policy if exists "students submit own resources" on public.resources;
create policy "students submit own resources" on public.resources for insert to authenticated with check (uploader_id=auth.uid() and status='pending');
drop policy if exists "moderators review resources" on public.resources;
create policy "moderators review resources" on public.resources for update to authenticated using (public.is_moderator()) with check (public.is_moderator());
drop policy if exists "users delete own pending resources" on public.resources;
create policy "users delete own pending resources" on public.resources for delete to authenticated using (uploader_id=auth.uid() and status='pending');

drop policy if exists "requests readable by owner or moderator" on public.resource_requests;
create policy "requests readable by owner or moderator" on public.resource_requests for select to authenticated using (requester_id=auth.uid() or public.is_moderator());
drop policy if exists "users create own requests" on public.resource_requests;
create policy "users create own requests" on public.resource_requests for insert to authenticated with check (requester_id=auth.uid());
drop policy if exists "users update own requests" on public.resource_requests;
create policy "users update own requests" on public.resource_requests for update to authenticated using (requester_id=auth.uid() or public.is_moderator()) with check (requester_id=auth.uid() or public.is_moderator());

insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
values('resource-files','resource-files',false,15728640,array['application/pdf','image/jpeg','image/png','text/plain','application/vnd.openxmlformats-officedocument.wordprocessingml.document','application/vnd.openxmlformats-officedocument.presentationml.presentation','application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'])
on conflict(id) do update set public=false, file_size_limit=15728640;

drop policy if exists "users upload into own folder" on storage.objects;
create policy "users upload into own folder" on storage.objects for insert to authenticated with check (bucket_id='resource-files' and (storage.foldername(name))[1]=auth.uid()::text);
drop policy if exists "approved resources can be downloaded" on storage.objects;
create policy "approved resources can be downloaded" on storage.objects for select to authenticated using (bucket_id='resource-files' and (exists(select 1 from public.resources r where r.storage_path=name and r.status='approved') or (storage.foldername(name))[1]=auth.uid()::text or public.is_moderator()));
drop policy if exists "owners delete own files" on storage.objects;
create policy "owners delete own files" on storage.objects for delete to authenticated using (bucket_id='resource-files' and (storage.foldername(name))[1]=auth.uid()::text);
