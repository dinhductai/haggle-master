-- Home module (docs/05-data-model.md): mom's verdict, one row per finished day.
CREATE TABLE home.day_results (
  day_id        uuid        PRIMARY KEY,
  player_id     uuid        NOT NULL,
  verdict       varchar(10) NOT NULL CHECK (verdict IN ('PRAISED', 'PUNISHED')),
  reasons       text[]      NOT NULL,
  outcome       varchar(40) NOT NULL,
  total_market  bigint      NOT NULL CHECK (total_market >= 0),
  total_paid    bigint      NOT NULL CHECK (total_paid >= 0),
  change_to_mom bigint      NOT NULL CHECK (change_to_mom >= 0),
  savings       bigint      NOT NULL CHECK (savings >= 0),
  arrival       int         NOT NULL CHECK (arrival BETWEEN 0 AND 1439),
  late          boolean     NOT NULL,
  court_wins    int         NOT NULL DEFAULT 0,
  created_at    timestamptz NOT NULL,
  CHECK (verdict = 'PRAISED' OR savings = 0)
);

CREATE INDEX day_results_by_player ON home.day_results (player_id, created_at);
