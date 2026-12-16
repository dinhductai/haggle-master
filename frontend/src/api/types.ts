/** Response bodies of docs/04-api.md. Money is integer VND, clocks are minutes since 00:00. */

export interface LineRef {
  key: string;
  params: Record<string, string | number>;
}

export interface PlayerView {
  playerId: string;
  kind: 'GUEST' | 'USER';
  displayName: string | null;
  guestTag: number | null;
  piggyBalance: number;
  skills: string[];
  stats: { daysPlayed: number; courtWins: number; punishments: number; bestSavings: number };
}

export type SessionStatus = 'OPEN' | 'PAUSED' | 'BOUGHT' | 'BANNED';

export interface DayView {
  dayId: string;
  number: number;
  status: 'SHOPPING' | 'FINISHED';
  timeslot: 'MORNING' | 'AFTERNOON';
  weather: string;
  clock: number;
  deadline: number;
  budget: number;
  cashLeft: number;
  position: string;
  shoppingList: {
    itemId: string;
    purchase: { stallId: string; pricePaid: number } | null;
  }[];
  stalls: {
    stallId: string;
    sellerId: string;
    location: string;
    flags: string[];
    banned: boolean;
    items: { itemId: string; askPrice: number; sessionStatus: SessionStatus | null }[];
    callout: LineRef;
  }[];
}

/** Random events on a walk through the market (docs/03-domain-rules.md section 5). */
export type MarketEvent = 'GOSSIP' | 'PICKPOCKET';

export interface CourtSessionView {
  sessionId: string;
  dayId: string;
  stallId: string;
  sellerId: string;
  itemId: string;
  status: SessionStatus;
  dignity: number;
  currentAsk: number;
  complaints: { id: string; used: boolean }[];
  clock: number;
  deadline: number;
  cashLeft: number;
  lastSellerLine: LineRef | null;
  /** Only on the response that walked to the stall; empty otherwise. */
  events: MarketEvent[];
}

export type Outcome =
  | 'OFFER_ABSURD'
  | 'OFFER_COUNTERED'
  | 'OFFER_FINAL'
  | 'OFFER_ACCEPTED'
  | 'COMPLAINT_VALID'
  | 'COMPLAINT_INVALID'
  | 'ACCEPTED_ASK';

export interface CourtActionResult {
  outcome: Outcome;
  reaction: {
    sellerLine: LineRef;
    judgeLine: LineRef | null;
    catsLaugh: boolean;
    heartLost: boolean;
  };
  purchase: { itemId: string; stallId: string; pricePaid: number } | null;
  session: CourtSessionView;
}

export interface DayResultView {
  dayId: string;
  verdict: 'PRAISED' | 'PUNISHED';
  reasons: ('LATE' | 'MISSING_ITEM' | 'OVERPAID')[];
  outcome: string;
  momLine: LineRef;
  items: { itemId: string; purchased: boolean; pricePaid: number | null; marketPrice: number }[];
  totalMarket: number;
  totalPaid: number;
  changeToMom: number;
  savings: number;
  arrival: number;
  late: boolean;
  piggyBalance: number;
  lostToPickpocket: number;
  /** What happened on the way out of the market; empty when the day was already over. */
  events: MarketEvent[];
}

export interface ShopOffer {
  itemId: string;
  kind: 'SKILL' | 'SNACK';
  price: number;
  owned: boolean;
}

/** Error codes of docs/04-api.md section 7; the client shows text by code. */
export type ErrorCode =
  | 'VALIDATION_ERROR'
  | 'UNAUTHENTICATED'
  | 'INSUFFICIENT_CASH'
  | 'INSUFFICIENT_PIGGY'
  | 'DAY_NOT_FOUND'
  | 'SESSION_NOT_FOUND'
  | 'STALL_NOT_FOUND'
  | 'SESSION_NOT_OPEN'
  | 'STALL_BANNED'
  | 'ITEM_ALREADY_BOUGHT'
  | 'ITEM_NOT_ON_LIST'
  | 'COMPLAINT_NOT_AVAILABLE'
  | 'COMPLAINT_ALREADY_USED'
  | 'DEADLINE_PASSED'
  | 'SKILL_ALREADY_OWNED'
  | 'CONCURRENT_MODIFICATION'
  | 'RATE_LIMITED'
  | 'UNSUPPORTED_REQUEST'
  | 'INTERNAL_ERROR'
  | 'NETWORK_ERROR';
