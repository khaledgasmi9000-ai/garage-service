import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, input } from '@angular/core';
import { PublicApi } from '../core/api';
import { AppointmentStatus, OrderStatus, Tracking } from '../core/models';
import { Actions, loader, refreshEvery } from '../core/ui';
import { Forms } from '../shared/form-dialog';
import { MoneyPipe, PriceTable } from '../shared/money';
import { Plate } from '../shared/plate';
import { Progress } from '../shared/status';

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

@Component({
  imports: [DatePipe, MoneyPipe, PriceTable, Plate, Progress],
  templateUrl: './track.html',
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
export class Track implements OnInit {
  readonly token = input.required<string>();
  private readonly api = inject(PublicApi);
  private readonly forms = inject(Forms);
  protected readonly actions = inject(Actions);
  protected readonly shop = this.api.shop;
  protected readonly data = loader(() => this.api.track(this.token()));

  protected readonly headline = computed(() => {
    const t = this.data.value();
    return t ? HEADLINES[t.orderStatus ?? t.appointmentStatus] : null;
  });
  protected readonly stopped = computed(() => {
    const t = this.data.value();
    return (
      t?.appointmentStatus === 'REJECTED' ||
      (t?.orderStatus ?? t?.appointmentStatus) === 'CANCELLED'
    );
  });

  constructor() {
    refreshEvery(10_000, () => {
      if (!this.actions.busy()) this.data.reload();
    });
  }

  ngOnInit() {
    this.data.reload();
  }

  protected approve(revision: number) {
    this.actions.run(
      this.api.approve(this.token(), revision),
      'Quote approved. We are getting to work.',
      (t: Tracking) => this.data.value.set(t),
      () => this.data.reload(),
    );
  }

  protected refuse(revision: number) {
    this.forms.open(
      {
        title: 'Refuse this quote?',
        text: 'The repair will not be done, and you can collect your car.',
        fields: [{ key: 'reason', label: 'Reason', type: 'textarea', optional: true }],
        submit: 'Refuse the quote',
        done: 'Quote refused.',
        save: (v) => this.api.refuse(this.token(), revision, v['reason'] ?? ''),
      },
      (t) => this.data.value.set(t),
    );
  }
}
