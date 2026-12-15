import type { ScreenPoint } from './path';

/** Moves a point along waypoints at a steady speed; the scene draws the sprite where it is. */
export class Walker {
  private queue: ScreenPoint[] = [];
  facing: 1 | -1 = 1;

  constructor(
    public position: ScreenPoint,
    private readonly speedPxPerSecond: number,
  ) {}

  get walking(): boolean {
    return this.queue.length > 0;
  }

  walkTo(waypoints: ScreenPoint[]): void {
    this.queue = [...waypoints];
  }

  stop(): void {
    this.queue = [];
  }

  /** Advances by `seconds`; returns true on the step that reaches the last waypoint. */
  step(seconds: number): boolean {
    let budget = this.speedPxPerSecond * seconds;
    while (budget > 0 && this.queue.length > 0) {
      const next = this.queue[0]!;
      const dx = next.x - this.position.x;
      const dy = next.y - this.position.y;
      const distance = Math.hypot(dx, dy);
      if (dx !== 0) this.facing = dx > 0 ? 1 : -1;
      if (distance <= budget) {
        this.position = { ...next };
        this.queue.shift();
        budget -= distance;
        if (this.queue.length === 0) return true;
      } else {
        this.position = {
          x: this.position.x + (dx / distance) * budget,
          y: this.position.y + (dy / distance) * budget,
        };
        budget = 0;
      }
    }
    return false;
  }
}
