import { Component, computed, input } from '@angular/core';
import { AppointmentStatus, BookingType, OrderStatus } from '../core/models';

type Tone = 'plain' | 'wait' | 'stop' | 'go' | 'work' | 'done';

const STATUS: Record<OrderStatus | AppointmentStatus, [label: string, tone: Tone]> = {
  REQUESTED: ['To confirm', 'wait'],
  CONFIRMED: ['Confirmed', 'go'],
  REJECTED: ['Rejected', 'plain'],
  CHECKED_IN: ['Checked in', 'done'],
  RECEIVED: ['To diagnose', 'plain'],
  DIAGNOSED: ['Quote to send', 'plain'],
  AWAITING_APPROVAL: ['Waiting for client', 'wait'],
  APPROVED: ['Checking stock', 'wait'],
  WAITING_PARTS: ['Parts missing', 'stop'],
  READY_FOR_REPAIR: ['Ready to start', 'go'],
  IN_PROGRESS: ['In repair', 'work'],
  COMPLETED: ['Ready to collect', 'done'],
  DELIVERED: ['Delivered', 'done'],
  REFUSED: ['Quote refused', 'plain'],
  CANCELLED: ['Cancelled', 'plain'],
};

/** What a client company reads, where the words of the shop would not fit. */
const COMPANY_LABEL: Partial<Record<OrderStatus | AppointmentStatus, string>> = {
  REQUESTED: 'Waiting for the shop',
  RECEIVED: 'Being diagnosed',
  DIAGNOSED: 'Quote being prepared',
  AWAITING_APPROVAL: 'To approve',
  APPROVED: 'Approved',
  WAITING_PARTS: 'Waiting for parts',
};

export const statusLabel = (status: OrderStatus | AppointmentStatus) => STATUS[status][0];

/** The stages a manager thinks in, for the filter of the repairs and the dashboard. */
export const STAGES: { label: string; statuses: OrderStatus[] }[] = [
  { label: 'Diagnosis', statuses: ['RECEIVED', 'DIAGNOSED'] },
  { label: 'Client approval', statuses: ['AWAITING_APPROVAL'] },
  { label: 'Parts', statuses: ['APPROVED', 'WAITING_PARTS'] },
  { label: 'Ready to start', statuses: ['READY_FOR_REPAIR'] },
  { label: 'In repair', statuses: ['IN_PROGRESS'] },
  { label: 'To collect', statuses: ['COMPLETED'] },
  { label: 'Delivered', statuses: ['DELIVERED'] },
  { label: 'Refused or cancelled', statuses: ['REFUSED', 'CANCELLED'] },
];

@Component({
  selector: 'app-status',
  template: `<span [class]="'badge ' + tone()">{{ label() }}</span>`,
  styles: `
    .badge {
      display: inline-block;
      padding: 3px 10px;
      border-radius: 4px;
      background: #e6e6e1;
      font-size: 0.875rem;
      font-weight: 600;
      white-space: nowrap;
    }
    .wait {
      background: #ffe08a;
    }
    .stop {
      background: #a11717;
      color: #fff;
    }
    .go {
      background: #bfe3f5;
    }
    .work {
      background: #14608c;
      color: #fff;
    }
    .done {
      background: #17191b;
      color: #fff;
    }
  `,
})
export class Status {
  readonly value = input.required<OrderStatus | AppointmentStatus>();
  readonly forCompany = input(false);
  protected readonly label = computed(
    () => (this.forCompany() && COMPANY_LABEL[this.value()]) || STATUS[this.value()][0],
  );
  protected readonly tone = computed(() => STATUS[this.value()][1]);
}

const FIXED_STEPS = ['Booked', 'Parts', 'Repair', 'Collection'];
const DIAGNOSIS_STEPS = ['Booked', 'Diagnosis', 'Approval', 'Parts', 'Repair', 'Collection'];

const STEP_OF: Partial<Record<OrderStatus, string>> = {
  RECEIVED: 'Diagnosis',
  DIAGNOSED: 'Diagnosis',
  AWAITING_APPROVAL: 'Approval',
  REFUSED: 'Approval',
  APPROVED: 'Parts',
  WAITING_PARTS: 'Parts',
  READY_FOR_REPAIR: 'Repair',
  IN_PROGRESS: 'Repair',
  COMPLETED: 'Collection',
  DELIVERED: 'Collection',
};

/** The road from booking to collection. Fixed-price services skip two steps. */
@Component({
  selector: 'app-progress',
  template: `
    <ol>
      @for (step of steps(); track step) {
        <li
          [class.past]="$index < current()"
          [class.now]="$index === current()"
          [attr.aria-current]="$index === current() ? 'step' : null"
        >
          {{ step }}
        </li>
      }
    </ol>
  `,
  styles: `
    ol {
      display: flex;
      gap: 4px;
      margin: 0;
      padding: 0;
      list-style: none;
    }
    li {
      flex: 1;
      min-width: 0;
      padding-top: 10px;
      border-top: 6px solid #d2d3ce;
      color: var(--muted);
      font-size: 0.9375rem;
      line-height: 1.2;
      overflow-wrap: anywhere;
    }
    .past {
      border-color: var(--ink);
      color: var(--ink);
    }
    .now {
      border-color: var(--red);
      color: var(--ink);
      font-weight: 600;
    }
    @media (max-width: 560px) {
      li:not(.now) {
        font-size: 0;
      }
      .now {
        flex: 2.4;
      }
    }
  `,
})
export class Progress {
  readonly type = input.required<BookingType>();
  readonly status = input<OrderStatus | null>(null);
  protected readonly steps = computed(() =>
    this.type() === 'FIXED_PRICE' ? FIXED_STEPS : DIAGNOSIS_STEPS,
  );
  protected readonly current = computed(() => {
    const status = this.status();
    if (!status) return 0;
    if (status === 'DELIVERED') return this.steps().length;
    return this.steps().indexOf(STEP_OF[status] ?? '');
  });
}
