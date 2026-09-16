create table if not exists users
(
    user_id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email          TEXT NOT NULL,
    first_name     TEXT NOT NULL,
    last_name      TEXT NOT NULL,
    username       TEXT unique NOT NULL,
    password       TEXT,
    google_subject TEXT UNIQUE,

    -- For logging purposes
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

    -- This is because we need the commissioner_id in the fantasy league creation
alter table fantasy_leagues
    add constraint fk_fantasy_leagues_commissioner
        foreign key (commissioner_id) references users(user_id);

alter table users add column sleeper_username text unique;
alter table users add column espn_swid text unique;
alter table users add column espn_s2 text unique;
