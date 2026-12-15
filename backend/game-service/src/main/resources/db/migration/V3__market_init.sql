-- Market module (docs/05-data-model.md). threshold and cost never leave the server.
CREATE TABLE market.days (
  id          uuid        PRIMARY KEY,
  player_id   uuid        NOT NULL,
  number      int         NOT NULL CHECK (number >= 1),
  seed        bigint      NOT NULL,
  timeslot    varchar(10) NOT NULL CHECK (timeslot IN ('MORNING', 'AFTERNOON')),
  weather     varchar(10) NOT NULL CHECK (weather IN ('SUNNY', 'RAINY', 'HUMID')),
  clock       int         NOT NULL CHECK (clock BETWEEN 0 AND 1439),
  deadline    int         NOT NULL CHECK (deadline BETWEEN 0 AND 1439),
  budget      bigint      NOT NULL CHECK (budget >= 0),
  cash_spent  bigint      NOT NULL DEFAULT 0 CHECK (cash_spent >= 0 AND cash_spent <= budget),
  position    varchar(40) NOT NULL,
  status      varchar(12) NOT NULL CHECK (status IN ('SHOPPING', 'FINISHED')),
  created_at  timestamptz NOT NULL,
  finished_at timestamptz NULL,
  version     bigint      NOT NULL,
  UNIQUE (player_id, number)
);

-- At most one day in progress per player; also settles two concurrent "start day" requests.
CREATE UNIQUE INDEX one_shopping_day_per_player ON market.days (player_id)
  WHERE status = 'SHOPPING';

CREATE TABLE market.shopping_items (
  day_id             uuid        NOT NULL REFERENCES market.days (id),
  item_id            varchar(40) NOT NULL,
  purchased_stall_id varchar(40) NULL,
  price_paid         bigint      NULL CHECK (price_paid >= 0),
  PRIMARY KEY (day_id, item_id)
);

CREATE TABLE market.day_stalls (
  day_id      uuid        NOT NULL REFERENCES market.days (id),
  stall_id    varchar(40) NOT NULL,
  seller_id   varchar(40) NOT NULL,
  personality varchar(12) NOT NULL,
  location    varchar(12) NOT NULL,
  flags       text[]      NOT NULL DEFAULT '{}',
  banned      boolean     NOT NULL DEFAULT false,
  PRIMARY KEY (day_id, stall_id)
);

CREATE TABLE market.stall_offers (
  day_id            uuid          NOT NULL,
  stall_id          varchar(40)   NOT NULL,
  item_id           varchar(40)   NOT NULL,
  market_price      bigint        NOT NULL,
  initial_ask       bigint        NOT NULL,
  threshold         bigint        NOT NULL,
  cost              bigint        NOT NULL,
  reputation_markup numeric(4, 2) NOT NULL DEFAULT 1.00,
  PRIMARY KEY (day_id, stall_id, item_id),
  FOREIGN KEY (day_id, stall_id) REFERENCES market.day_stalls (day_id, stall_id),
  CHECK (cost <= threshold AND threshold < initial_ask)
);
