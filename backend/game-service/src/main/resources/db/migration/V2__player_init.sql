-- Player module (docs/05-data-model.md). Other modules refer to players by id only.
-- display_name is null for guests: the client shows "Guest <guestTag>" instead, and the tag is
-- derived from the id, so it needs no column.
CREATE TABLE player.players (
  id            uuid         PRIMARY KEY,
  subject       varchar(200) NOT NULL UNIQUE,
  kind          varchar(10)  NOT NULL CHECK (kind IN ('GUEST', 'USER')),
  display_name  varchar(60)  NULL,
  piggy_balance bigint       NOT NULL DEFAULT 0 CHECK (piggy_balance >= 0),
  merged_into   uuid         NULL,
  created_at    timestamptz  NOT NULL,
  version       bigint       NOT NULL
);

CREATE TABLE player.player_skills (
  player_id   uuid        NOT NULL REFERENCES player.players (id),
  skill_id    varchar(40) NOT NULL,
  acquired_at timestamptz NOT NULL,
  PRIMARY KEY (player_id, skill_id)
);

CREATE TABLE player.player_stats (
  player_id     uuid   PRIMARY KEY REFERENCES player.players (id),
  days_played   int    NOT NULL DEFAULT 0,
  court_wins    int    NOT NULL DEFAULT 0,
  punishments   int    NOT NULL DEFAULT 0,
  best_savings  bigint NOT NULL DEFAULT 0,
  snacks_bought int    NOT NULL DEFAULT 0
);
