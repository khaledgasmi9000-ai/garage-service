import { DatePipe } from '@angular/common';
import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { BillingApi, InventoryApi, WorkshopApi } from '../core/api';
import { loader, refreshEvery } from '../core/ui';
import { MoneyPipe } from '../shared/money';
import { STAGES } from '../shared/status';

const OPEN_STAGES = STAGES.slice(0, 6);

/** Start of the day for a manager: what waits for an answer, where the cars are, what to order. */
@Component({
  imports: [DatePipe, RouterLink, MoneyPipe],
  template: `
    <div class="page">
      <div class="page-head">
        <h1>Dashboard</h1>
        <p class="muted">{{ today | date: 'EEEE d MMMM y' }}</p>
      </div>
      @if (data.error()) {
        <p class="error" role="alert">{{ data.error() }}</p>
      }
      <div class="grid">
        @if (data.value(); as d) {
          <section class="panel stack">
            <h2>Visits</h2>
            <a class="figure" routerLink="/staff/appointments">
              <strong>{{ d.visitsToConfirm }}</strong><span>to confirm</span>
            </a>
            <a class="figure" routerLink="/staff/appointments">
              <strong>{{ d.visitsToday }}</strong><span>still expected today</span>
            </a>
          </section>

          <section class="panel stack">
            <h2>Repairs in the shop: {{ inShop() }}</h2>
            <ul>
              @for (s of stages(); track s.label) {
                <li>
                  <a routerLink="/staff/orders" [queryParams]="{ stage: s.label }">{{ s.label }}</a>
                  <span class="track"><span class="bar" [style.width.%]="s.share"></span></span>
                  <span class="num">{{ s.count }}</span>
                </li>
              }
            </ul>
          </section>
        } @else if (!data.error()) {
          <p>Loading the dashboard…</p>
        }

        <section class="panel stack">
          <h2>Invoiced, tax included</h2>
          @if (billing.error()) {
            <p class="error" role="alert">{{ billing.error() }}</p>
          }
          <ul class="months">
            @for (m of months(); track m.month) {
              <li [class.now]="$last">
                <span>{{ m.month + '-01' | date: 'MMM y' }}</span>
                <span class="track"><span class="bar" [style.width.%]="m.share"></span></span>
                <span class="num">
                  {{ m.total | money }}
                  <small>{{ m.invoices }} {{ m.invoices === 1 ? 'invoice' : 'invoices' }}</small>
                </span>
              </li>
            }
          </ul>
        </section>

        <section class="panel stack">
          <h2>Parts to order{{ low.value() ? ': ' + low.value()!.totalElements : '' }}</h2>
          @if (low.error()) {
            <p class="error" role="alert">{{ low.error() }}</p>
          }
          @if (low.value(); as parts) {
            @if (parts.totalElements) {
              <table>
                <thead>
                  <tr>
                    <th scope="col">Part</th>
                    <th scope="col" class="num">Available</th>
                    <th scope="col" class="num">Limit</th>
                  </tr>
                </thead>
                <tbody>
                  @for (p of parts.content.slice(0, shown); track p.id) {
                    <tr>
                      <td>
                        {{ p.name }}<small>{{ p.reference }}</small>
                      </td>
                      <td class="num">
                        <strong [class.error]="p.available === 0">{{ p.available }}</strong>
                      </td>
                      <td class="num">{{ p.lowStockThreshold }}</td>
                    </tr>
                  }
                </tbody>
              </table>
              <a routerLink="/staff/parts" [queryParams]="{ low: true }">See them in Parts</a>
            } @else {
              <p class="muted">Every part is above its limit.</p>
            }
          }
        </section>
      </div>
    </div>
  `,
  styles: `
    .grid {
      display: grid;
      grid-template-columns: minmax(0, 2fr) minmax(0, 3fr);
      gap: 20px;
    }
    .figure {
      display: flex;
      align-items: baseline;
      gap: 10px;
      text-decoration: none;
    }
    .figure span {
      text-decoration: underline;
    }
    .figure strong {
      min-width: 1ch;
      color: var(--ink);
      font: 700 2.6rem/1 var(--head);
      font-variant-numeric: tabular-nums;
    }
    ul {
      display: grid;
      gap: 12px;
      margin: 0;
      padding: 0;
      list-style: none;
    }
    li {
      display: grid;
      grid-template-columns: 8.5rem minmax(0, 1fr) 2rem;
      align-items: center;
      gap: 12px;
    }
    .months li {
      grid-template-columns: 5rem minmax(0, 1fr) 8.5rem;
    }
    .now {
      font-weight: 600;
    }
    .track {
      border-left: 1px solid var(--muted);
    }
    .bar {
      display: block;
      height: 14px;
      border-radius: 0 4px 4px 0;
      background: #14608c;
    }
    small {
      display: block;
      color: var(--muted);
      font-size: 0.875rem;
      font-weight: 400;
    }
    @media (max-width: 860px) {
      .grid {
        grid-template-columns: minmax(0, 1fr);
      }
    }
  `,
})
export class DashboardPage {
  private readonly workshop = inject(WorkshopApi);
  private readonly inventory = inject(InventoryApi);
  protected readonly shown = 5;
  protected today = new Date();
  protected readonly data = loader(() => this.workshop.dashboard());
  /** Apart from the rest: the page stays useful when Inventory or Billing does not answer. */
  protected readonly low = loader(() => this.inventory.parts('', true));
  private readonly billingApi = inject(BillingApi);
  protected readonly billing = loader(() => this.billingApi.summary());

  protected readonly stages = computed(() => {
    const open = this.data.value()?.openOrders ?? {};
    return withShare(
      OPEN_STAGES.map(({ label, statuses }) => ({
        label,
        count: statuses.reduce((sum, status) => sum + (open[status] ?? 0), 0),
      })),
      (stage) => stage.count,
    );
  });
  protected readonly inShop = computed(() => this.stages().reduce((sum, s) => sum + s.count, 0));
  protected readonly months = computed(() =>
    withShare(this.billing.value()?.months ?? [], (month) => month.total),
  );

  constructor() {
    this.refresh();
    refreshEvery(30_000, () => this.refresh());
  }

  private refresh() {
    this.today = new Date();
    this.data.reload();
    this.low.reload();
    this.billing.reload();
  }
}

/** Adds the length of the bar, as a percentage of the longest one. */
function withShare<T>(rows: T[], value: (row: T) => number) {
  const longest = Math.max(...rows.map(value), 0);
  return rows.map((row) => ({ ...row, share: longest ? (100 * value(row)) / longest : 0 }));
}
