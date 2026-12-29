import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, effect, inject, input, untracked } from '@angular/core';
import { RouterLink } from '@angular/router';
import { BillingApi, OrderAction, WorkshopApi } from '../core/api';
import { Auth } from '../core/auth';
import { OrderDetail, OrderStatus } from '../core/models';
import { Actions, loader, refreshEvery } from '../core/ui';
import { Forms } from '../shared/form-dialog';
import { PriceTable } from '../shared/money';
import { Plate } from '../shared/plate';
import { Progress, Status, statusLabel } from '../shared/status';
import { QuoteEditor } from './quote-editor';

const CANCELLABLE: OrderStatus[] = [
  'RECEIVED',
  'DIAGNOSED',
  'AWAITING_APPROVAL',
  'APPROVED',
  'WAITING_PARTS',
  'READY_FOR_REPAIR',
];

@Component({
  imports: [DatePipe, RouterLink, PriceTable, Plate, Progress, Status, QuoteEditor],
  templateUrl: './order-detail.html',
  styles: `
    .title {
      display: grid;
      gap: 10px;
      margin-bottom: 24px;
    }
    .title app-plate {
      font-size: 1.35rem;
    }
    .columns {
      display: grid;
      grid-template-columns: minmax(0, 2fr) minmax(270px, 1fr);
      align-items: start;
      gap: 20px;
      margin-top: 28px;
    }
    .next {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: 14px;
      background: var(--ink);
      color: #fff;
    }
    .next p {
      flex: 1 1 260px;
    }
    .next .btn:not(.main) {
      border-color: #fff;
      color: #fff;
    }
    .next .btn:not(.main):hover {
      background: #ffffff1f;
    }
    .next.stopped {
      background: #a11717;
    }
    .history {
      display: grid;
      gap: 10px;
      margin: 0;
      padding: 0;
      list-style: none;
    }
    .history span {
      display: block;
      color: var(--muted);
      font-size: 0.9375rem;
    }
    @media (max-width: 900px) {
      .columns {
        grid-template-columns: minmax(0, 1fr);
      }
    }
  `,
})
export class OrderPage implements OnInit {
  readonly id = input.required<string>();
  private readonly api = inject(WorkshopApi);
  private readonly forms = inject(Forms);
  protected readonly auth = inject(Auth);
  protected readonly actions = inject(Actions);
  protected readonly label = statusLabel;
  protected readonly data = loader(() => this.api.order(Number(this.id())));

  /** From another service, a moment after the end of the repair: the page works without it. */
  private readonly billing = inject(BillingApi);
  protected readonly invoice = loader(() => this.billing.ofRepair(Number(this.id())));
  protected readonly hasInvoice = (order: OrderDetail) =>
    order.status === 'COMPLETED' || order.status === 'DELIVERED';

  private readonly isMine = computed(
    () =>
      this.auth.user()?.role === 'MECHANIC' &&
      this.data.value()?.mechanicId === this.auth.user()?.id,
  );
  protected readonly editing = computed(() => {
    const status = this.data.value()?.status;
    return (
      (this.isMine() && (status === 'RECEIVED' || status === 'DIAGNOSED')) ||
      (this.auth.isManager() && status === 'DIAGNOSED')
    );
  });
  protected readonly canAssign = computed(() => {
    const status = this.data.value()?.status;
    return this.auth.isManager() && !!status && [...CANCELLABLE, 'IN_PROGRESS'].includes(status);
  });
  protected readonly canCancel = computed(() => {
    const status = this.data.value()?.status;
    return this.auth.isManager() && !!status && CANCELLABLE.includes(status);
  });

  /** One sentence on what happens now, and the button for it when it is this person's turn. */
  protected readonly next = computed<{
    text: string;
    action?: { label: string; run: OrderAction; done: string };
  } | null>(() => {
    const o = this.data.value();
    if (!o) return null;
    const mine = this.isMine();
    const who = o.mechanicName ?? 'a mechanic';
    switch (o.status) {
      case 'RECEIVED':
        if (!o.mechanicId) return { text: 'Assign a mechanic to start the diagnosis.' };
        return {
          text: mine
            ? 'Examine the car, then write the diagnosis and the quote.'
            : `${who} is examining the car.`,
        };
      case 'DIAGNOSED':
        return { text: 'Check the quote, then send it to the client.' };
      case 'AWAITING_APPROVAL':
        return {
          text: `The client has the quote. Need to follow up? Call ${o.customerPhone}.`,
          action: {
            label: 'Take back the quote',
            run: 'quote/revise',
            done: 'You can edit the quote again.',
          },
        };
      case 'APPROVED':
        return { text: 'Approved. The stock is being checked.' };
      case 'WAITING_PARTS':
        return {
          text: `Missing: ${o.missingParts.join(', ')}. The order moves on by itself when the stock is recorded.`,
        };
      case 'READY_FOR_REPAIR':
        if (!o.mechanicId) return { text: 'Everything is ready. Assign a mechanic to start.' };
        return mine
          ? {
              text: 'Everything is ready.',
              action: { label: 'Start the repair', run: 'start', done: 'Repair started.' },
            }
          : { text: `Everything is ready for ${who}.` };
      case 'IN_PROGRESS':
        return mine
          ? {
              text: 'Finishing starts the invoice and tells the client.',
              action: {
                label: 'Finish the repair',
                run: 'complete',
                done: 'Repair finished. The client has been told.',
              },
            }
          : { text: `${who} is working on the car.` };
      case 'COMPLETED':
        return this.auth.isManager()
          ? {
              text: 'The client knows the car is ready.',
              action: { label: 'Hand over the car', run: 'deliver', done: 'Car handed over.' },
            }
          : { text: 'Done. The client will collect the car.' };
      default:
        return null;
    }
  });

  constructor() {
    // Each time the repair is read again, until its invoice exists.
    effect(() => {
      const order = this.data.value();
      if (order && this.hasInvoice(order)) {
        untracked(() => {
          if (this.invoice.value()?.state !== 'ISSUED') this.invoice.reload();
        });
      }
    });
    refreshEvery(4000, () => {
      // Never refresh under someone who is writing a quote.
      if (!this.editing() && !this.actions.busy()) this.data.reload();
    });
  }

  ngOnInit() {
    this.data.reload();
  }

  protected act(action: { run: OrderAction; done: string }) {
    this.actions.run(
      this.api.act(Number(this.id()), action.run),
      action.done,
      (order) => this.data.value.set(order),
      () => this.data.reload(),
    );
  }

  protected assign(order: OrderDetail) {
    this.actions.run(this.api.mechanics(), '', (mechanics) =>
      this.forms.open(
        {
          title: 'Assign a mechanic',
          fields: [
            {
              key: 'mechanicId',
              label: 'Mechanic',
              type: 'select',
              value: order.mechanicId,
              options: mechanics.map((m) => ({ value: m.id, label: m.fullName })),
            },
          ],
          submit: 'Assign',
          done: 'Mechanic assigned.',
          save: (v) => this.api.assign(order.id, v['mechanicId']),
        },
        (updated) => this.data.value.set(updated),
      ),
    );
  }

  protected cancel(order: OrderDetail) {
    this.forms.open(
      {
        title: `Cancel ${order.number}?`,
        text: 'Reserved parts go back to stock and the client is told by email. This cannot be undone.',
        submit: 'Cancel the repair',
        done: 'Repair cancelled.',
        save: () => this.api.act(order.id, 'cancel'),
      },
      (updated) => this.data.value.set(updated),
    );
  }
}
