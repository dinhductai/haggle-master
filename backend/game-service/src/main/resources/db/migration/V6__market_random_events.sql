-- Random events (docs/03-domain-rules.md section 5): each happens at most once a day. Money taken
-- by the pickpocket leaves the pocket like a purchase, so both together stay within the budget.
ALTER TABLE market.days
  ADD COLUMN gossiped       boolean NOT NULL DEFAULT false,
  ADD COLUMN pickpocket_loss bigint NOT NULL DEFAULT 0 CHECK (pickpocket_loss >= 0);

ALTER TABLE market.days DROP CONSTRAINT days_check; -- the cash_spent check of V3 (named by PostgreSQL)
ALTER TABLE market.days
  ADD CONSTRAINT days_cash_within_budget
  CHECK (cash_spent >= 0 AND cash_spent + pickpocket_loss <= budget);
