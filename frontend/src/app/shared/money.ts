import { Component, Pipe, PipeTransform, inject, input } from '@angular/core';
import { PublicApi } from '../core/api';
import { Quote } from '../core/models';

/** 145 -> "145.000 TND". The currency comes from the shop settings. */
@Pipe({ name: 'money' })
export class MoneyPipe implements PipeTransform {
  private readonly api = inject(PublicApi);

  transform(amount: number | null | undefined): string {
    if (amount === null || amount === undefined) return '';
    const currency = this.api.shop().currency;
    const digits = new Intl.NumberFormat('en', {
      style: 'currency',
      currency,
    }).resolvedOptions().maximumFractionDigits;
    const text = amount.toLocaleString('en', {
      minimumFractionDigits: digits,
      maximumFractionDigits: digits,
    });
    return `${text} ${currency}`;
  }
}

/** Without lines, only the totals are shown. */
type Priced = Pick<Quote, 'subtotal' | 'taxRate' | 'taxAmount' | 'total'> &
  Partial<Pick<Quote, 'lines'>>;

@Component({
  selector: 'app-line-table',
  imports: [MoneyPipe],
  template: `
    <div class="table-wrap">
      <table>
        <thead>
          <tr>
            <th scope="col">Description</th>
            <th scope="col" class="num">Quantity</th>
            <th scope="col" class="num">Unit price</th>
            <th scope="col" class="num">Amount</th>
          </tr>
        </thead>
        <tbody>
          @for (line of lines(); track $index) {
            <tr>
              <td>{{ line.description }}</td>
              <td class="num">{{ line.quantity }}{{ line.type === 'LABOR' ? ' h' : '' }}</td>
              <td class="num">{{ line.unitPrice | money }}</td>
              <td class="num">{{ line.lineTotal | money }}</td>
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
  styles: `
    /* On a phone, the quantity and the amount are enough. */
    @media (max-width: 520px) {
      th:nth-child(3),
      td:nth-child(3) {
        display: none;
      }
    }
  `,
})
export class LineTable {
  readonly lines = input.required<Quote['lines']>();
}

/** Lines and totals, shared by quotes and invoices. */
@Component({
  selector: 'app-price-table',
  imports: [LineTable, MoneyPipe],
  template: `
    @let q = quote();
    @if (q.lines) {
      <app-line-table [lines]="q.lines" />
    }
    <dl>
      <dt>Before tax</dt>
      <dd class="num">{{ q.subtotal | money }}</dd>
      <dt>Tax ({{ q.taxRate }}%)</dt>
      <dd class="num">{{ q.taxAmount | money }}</dd>
      <dt class="total">Total</dt>
      <dd class="num total">{{ q.total | money }}</dd>
    </dl>
  `,
  styles: `
    dl {
      display: grid;
      grid-template-columns: auto auto;
      justify-content: end;
      gap: 4px 28px;
      margin: 16px 12px 0 0;
    }
    dl dt {
      padding: 0;
    }
    dd {
      margin: 0;
    }
    .total {
      font: 700 1.4rem/1.4 var(--head);
    }
  `,
})
export class PriceTable {
  readonly quote = input.required<Priced>();
}
