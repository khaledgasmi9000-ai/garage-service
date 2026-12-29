import { DatePipe } from '@angular/common';
import { Component, computed, inject, input, output } from '@angular/core';
import { PublicApi } from '../core/api';
import { AppointmentStatus, OrderStatus, Tracking } from '../core/models';
import { Actions } from '../core/ui';
import { MoneyPipe, PriceTable } from './money';
import { Plate } from './plate';
import { Progress } from './status';

/** What the client reads first, for each stage. */
const HEADLINES: Record<OrderStatus | AppointmentStatus, [title: string, text: string]> = {
  REQUESTED: ['We received your request', 'We will email you the time of your visit.'],
  CONFIRMED: ['Your visit is confirmed', 'Bring your car at the time below.'],
  REJECTED: ['We cannot take this request', 'Call us to find another solution.'],
  CHECKED_IN: ['Your car is with us', 'The work will start soon.'],
  RECEIVED: ['Your car is with us', 'A mechanic is looking for the cause of the problem.'],
  DIAGNOSED: ['We found the problem', 'The mechanic is preparing your quote.'],
  AWAITING_APPROVAL: ['Your quote is ready', 'The repair starts once you approve it.'],
  APPROVED: ['The work is approved', 'We are setting the parts aside.'],
  WAITING_PARTS: ['We are waiting for a part', 'The repair starts as soon as it arrives.'],
  READY_FOR_REPAIR: ['The parts are ready', 'A mechanic will start the work soon.'],
  IN_PROGRESS: ['Your car is being repaired', 'We will email you when it is ready.'],
  COMPLETED: ['Your car is ready', 'You can collect it during opening hours.'],
  DELIVERED: ['Your car is back with you', 'Thank you for your visit.'],
  REFUSED: ['You refused the quote', 'Call us to arrange the collection of your car.'],
  CANCELLED: ['This visit was cancelled', 'Call us if you have any questions.'],
};

/** One repair, as its client sees it: with the private link, or signed in for a company. */
@Component({
  selector: 'app-repair-view',
  imports: [DatePipe, MoneyPipe, PriceTable, Plate, Progress],
  templateUrl: './repair-view.html',
  styles: `
    .top {
      padding: 40px max(16px, calc((100% - 1160px) / 2)) 36px;
      background: var(--paper);
    }
    h1 {
      font-size: clamp(2rem, 5vw, 3rem);
    }
    .lead {
      margin-bottom: 14px;
      font-size: 1.15rem;
    }
    .columns {
      display: grid;
      grid-template-columns: minmax(0, 2fr) minmax(260px, 1fr);
      align-items: start;
      gap: 20px;
    }
    .answer {
      display: flex;
      flex-wrap: wrap;
      justify-content: flex-end;
      gap: 10px;
      margin-top: 8px;
    }
    @media (max-width: 860px) {
      .columns {
        grid-template-columns: minmax(0, 1fr);
      }
    }
  `,
})
export class RepairView {
  readonly t = input.required<Tracking>();
  /** Answers to the quote, with the revision that was shown. */
  readonly approved = output<number>();
  readonly refused = output<number>();
  protected readonly busy = inject(Actions).busy;
  protected readonly shop = inject(PublicApi).shop;

  protected readonly headline = computed(
    () => HEADLINES[this.t().orderStatus ?? this.t().appointmentStatus],
  );
  protected readonly stopped = computed(
    () =>
      this.t().appointmentStatus === 'REJECTED' ||
      (this.t().orderStatus ?? this.t().appointmentStatus) === 'CANCELLED',
  );
}
