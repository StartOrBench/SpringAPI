create table if not exists fantasy_leagues(
    /* want to keep this as imported from league hosting APIs so we
     are not storing duplicate leagues*/
    league_id bigint generated always as identity primary key,
    external_id bigint,
    provider varchar(20), --e.g. 'SLEEPER', 'ESP' etc. null for native
    commissioner_id uuid,
    season int not null,
    league_name varchar(100) not null,
    visibility varchar(20) not null,
    join_policy varchar(30) not null,
    roster_size int not null,
    num_teams int not null,
    current_week int,
    league_rules JSONB, --fk eventually
    draft_id bigint, --fk eventually
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
    );
