-- Audit trail of the automatic wholesale-bulletin import: one row per article processed (or per failed fetch).
-- An article with status OK / PARTIAL / EMPTY is never processed again.

create table bulletin_import_runs (
    id              bigserial primary key,
    source          varchar(40)  not null,
    article_id      varchar(40),
    article_url     varchar(500),
    article_title   varchar(300),
    published_on    date,
    run_trigger     varchar(20)  not null check (run_trigger in ('SCHEDULED','MANUAL')),
    status          varchar(12)  not null check (status in ('OK','PARTIAL','EMPTY','FAILED')),
    imported_count  integer      not null default 0,
    skipped_count   integer      not null default 0,
    details         text         not null default '{}',
    error           varchar(1000),
    created_at      timestamptz  not null default now()
);

create index ix_bulletin_runs_article on bulletin_import_runs (source, article_id);
create index ix_bulletin_runs_created on bulletin_import_runs (created_at desc);
