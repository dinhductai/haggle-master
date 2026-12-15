-- Courtroom module (docs/05-data-model.md). threshold never leaves the server.
CREATE TABLE courtroom.court_sessions (
  id              uuid        PRIMARY KEY,
  day_id          uuid        NOT NULL,
  stall_id        varchar(40) NOT NULL,
  item_id         varchar(40) NOT NULL,
  status          varchar(10) NOT NULL CHECK (status IN ('OPEN', 'PAUSED', 'BOUGHT', 'BANNED')),
  dignity         smallint    NOT NULL CHECK (dignity >= 0),
  current_ask     bigint      NOT NULL,
  threshold       bigint      NOT NULL,
  counter_count   smallint    NOT NULL DEFAULT 0,
  used_complaints text[]      NOT NULL DEFAULT '{}',
  price_paid      bigint      NULL,
  created_at      timestamptz NOT NULL,
  updated_at      timestamptz NOT NULL,
  version         bigint      NOT NULL,
  UNIQUE (day_id, stall_id, item_id)
);

-- At most one open session per day: entering another stall pauses the open one.
CREATE UNIQUE INDEX one_open_session_per_day ON courtroom.court_sessions (day_id)
  WHERE status = 'OPEN';

-- Append-only record of what happened, for replay and debugging; also holds the last seller line.
CREATE TABLE courtroom.court_events (
  session_id uuid        NOT NULL REFERENCES courtroom.court_sessions (id),
  seq        int         NOT NULL,
  type       varchar(30) NOT NULL,
  payload    jsonb       NOT NULL,
  clock      int         NOT NULL,
  created_at timestamptz NOT NULL,
  PRIMARY KEY (session_id, seq)
);
