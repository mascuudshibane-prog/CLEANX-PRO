# DERON ANIME

A responsive anime discovery and streaming catalog built with React, Vite and Supabase.

## Features
- Responsive black and soft-red interface
- Supabase email/password sign up, login and password reset
- User profiles and role-based admin access
- Anime catalog, search, genre filtering and featured titles
- Watchlist, watch history, comments and notifications
- Admin anime management
- Episode records with licensed video and subtitle URLs
- Row Level Security policies and database indexes

## Setup
1. Create a Supabase project.
2. Open the Supabase SQL Editor and run `supabase/schema.sql`.
3. Copy `.env.example` to `.env.local` and set `VITE_SUPABASE_URL` and `VITE_SUPABASE_ANON_KEY`.
4. Run `npm install` then `npm run dev`.
5. In Supabase Authentication, configure the site URL and email confirmation settings.
6. Sign up with the intended admin email and confirm it.
7. Run the admin promotion SQL at the bottom of `supabase/schema.sql`, replacing the email with your own address.
8. Add the two Vite environment variables to Vercel and deploy from this GitHub repository.

## Admin security
Never place a password, Supabase service-role key, or secret key in frontend code or GitHub. The admin role is stored in the protected profiles table. Only a trusted project owner should run the promotion SQL. Do not promote users based on editable user metadata.

## Video rights
Only add video and subtitle URLs that you own, have licensed, or are authorized to distribute. Anime metadata APIs do not grant streaming rights.

## Build
`npm run build`
