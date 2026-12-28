import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { ActivatedRoute } from '@angular/router';
import { InventoryApi } from '../core/api';
import { Auth } from '../core/auth';
import { Part, PartInput, StockMovement } from '../core/models';
import { Actions, tableSearch } from '../core/ui';
import { Field, FormValues, Forms } from '../shared/form-dialog';
import { Icon } from '../shared/icon';
import { MoneyPipe } from '../shared/money';
import { Pager } from '../shared/pager';
import { RowAction, RowActions } from '../shared/row-actions';
import { SearchBar } from '../shared/search-bar';

const MOVEMENTS = { RECEIPT: 'Received', CONSUMPTION: 'Used', ADJUSTMENT: 'Corrected' };

@Component({
  imports: [
    DatePipe,
    Icon,
    MatInputModule,
    MatSelectModule,
    MoneyPipe,
    Pager,
    RowActions,
    SearchBar,
  ],
  template: `
    <div class="page">
      <div class="page-head">
        <h1>Parts</h1>
        @if (auth.isManager()) {
          <button class="btn" type="button" (click)="edit(null)">
            <app-icon name="add" />Add a part
          </button>
        }
      </div>
      <div class="panel stack">
        <app-search-bar [search]="search">
          <div class="filters">
            <mat-form-field>
              <mat-label>Search by name or reference</mat-label>
              <input
                matInput
                type="search"
                [disabled]="!search.editing()"
                [value]="search.filters().text"
                (input)="search.set({ text: $any($event.target).value })"
              />
            </mat-form-field>
            <mat-form-field>
              <mat-label>Stock</mat-label>
              <mat-select
                [disabled]="!search.editing()"
                [value]="search.filters().low"
                (selectionChange)="search.set({ low: $event.value })"
              >
                <mat-option [value]="false">All parts</mat-option>
                <mat-option [value]="true">Low stock</mat-option>
              </mat-select>
            </mat-form-field>
          </div>
        </app-search-bar>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th scope="col">Part</th>
                <th scope="col" class="num">Available</th>
                <th scope="col" class="num">Reserved</th>
                <th scope="col" class="num">Price before tax</th>
                @if (auth.isManager()) {
                  <th scope="col"><span class="hidden-field">Actions</span></th>
                }
              </tr>
            </thead>
            <tbody>
              @for (p of search.rows(); track p.id) {
                <tr [class.off]="!p.active">
                  <td>
                    {{ p.name }}<small>{{ p.reference }}{{ p.active ? '' : ', inactive' }}</small>
                  </td>
                  <td class="num">
                    <span
                      [class.low]="p.active && p.available <= p.lowStockThreshold"
                      [class.none]="p.active && p.available === 0"
                      >{{ p.available }}</span
                    >
                  </td>
                  <td class="num">{{ p.reserved }}</td>
                  <td class="num">{{ p.unitPrice | money }}</td>
                  @if (auth.isManager()) {
                    <td class="actions">
                      <app-row-actions [actions]="actionsFor(p)" [of]="p.name" />
                    </td>
                  }
                </tr>
                @if (opened()?.partId === p.id) {
                  <tr>
                    <td colspan="5" class="moves">
                      @for (m of opened()?.moves; track m.id) {
                        <p>
                          <strong>{{ m.quantity > 0 ? '+' : '' }}{{ m.quantity }}</strong>
                          {{ labels[m.type] }}: {{ m.reason }}
                          <span class="muted"
                            >{{ m.createdAt | date: 'd MMM, HH:mm' }}, {{ m.createdBy }}</span
                          >
                        </p>
                      } @empty {
                        <p class="muted">The stock has not changed yet.</p>
                      }
                    </td>
                  </tr>
                }
              } @empty {
                <tr>
                  <td colspan="5" class="empty">
                    {{ search.rows() ? 'No part matches this search.' : '' }}
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        <app-pager [search]="search" />
      </div>
    </div>
  `,
  styles: `
    small {
      display: block;
      color: var(--muted);
      font-size: 0.875rem;
    }
    .low,
    .none {
      padding: 3px 9px;
      border-radius: 4px;
      background: #ffe08a;
      font-weight: 600;
    }
    .none {
      background: #a11717;
      color: #fff;
    }
    .off {
      opacity: 0.6;
    }
    .moves {
      padding: 12px 16px;
      background: var(--ground);
    }
  `,
})
export class Parts {
  protected readonly auth = inject(Auth);
  private readonly api = inject(InventoryApi);
  private readonly forms = inject(Forms);
  private readonly actions = inject(Actions);
  protected readonly labels = MOVEMENTS;
  protected readonly search = tableSearch(
    () => ({ text: '', low: false }),
    ({ text, low }, page) => this.api.parts(text, low, page),
    // The dashboard and the low stock email open this page on the parts to order.
    { low: inject(ActivatedRoute).snapshot.queryParamMap.get('low') === 'true' },
  );
  protected readonly opened = signal<{ partId: number; moves: StockMovement[] } | null>(null);

  private readonly refresh = () => {
    this.opened.set(null);
    this.search.reload();
  };

  protected actionsFor(part: Part): RowAction[] {
    const shown = this.opened()?.partId === part.id;
    return [
      { label: 'Receive', icon: 'receive', run: () => this.receive(part) },
      { label: 'Edit', icon: 'edit', run: () => this.edit(part) },
      { label: 'Correct stock', icon: 'adjust', run: () => this.correct(part) },
      {
        label: shown ? 'Hide history' : 'Show history',
        icon: 'history',
        run: () => this.history(part),
      },
    ];
  }

  protected history(part: Part) {
    if (this.opened()?.partId === part.id) return this.opened.set(null);
    this.actions.run(this.api.movements(part.id), '', (page) =>
      this.opened.set({ partId: part.id, moves: page.content }),
    );
  }

  protected receive(part: Part) {
    this.forms.open(
      {
        title: `Receive ${part.name}`,
        text: 'Repairs waiting for this part move on automatically.',
        fields: [
          { key: 'quantity', label: 'Quantity received', type: 'number', min: 1, value: 1 },
          { key: 'reason', label: 'Delivery note', optional: true },
        ],
        submit: 'Add to stock',
        icon: 'add',
        done: 'Stock updated.',
        save: (v) => this.api.receive(part.id, v['quantity'], v['reason'] ?? ''),
      },
      this.refresh,
    );
  }

  protected correct(part: Part) {
    this.forms.open(
      {
        title: `Correct the stock of ${part.name}`,
        text: `The stock is ${part.onHand}, including ${part.reserved} reserved.`,
        fields: [
          {
            key: 'quantity',
            label: 'Difference',
            type: 'number',
            hint: 'For example -1 for a broken part',
          },
          { key: 'reason', label: 'Reason' },
        ],
        submit: 'Correct stock',
        done: 'Stock corrected.',
        save: (v) => this.api.adjust(part.id, v['quantity'], v['reason']),
      },
      this.refresh,
    );
  }

  protected edit(part: Part | null) {
    const fields: Field[] = [
      { key: 'reference', label: 'Reference', value: part?.reference },
      { key: 'name', label: 'Name', value: part?.name },
      {
        key: 'unitPrice',
        label: 'Price before tax',
        type: 'number',
        min: 0,
        value: part?.unitPrice,
      },
      {
        key: 'lowStockThreshold',
        label: 'Warn when stock reaches',
        type: 'number',
        min: 0,
        value: part?.lowStockThreshold ?? 2,
      },
    ];
    if (part) {
      fields.push({
        key: 'active',
        label: 'Use in new quotes',
        type: 'select',
        value: part.active,
        options: [
          { value: true, label: 'Yes' },
          { value: false, label: 'No' },
        ],
      });
    }
    this.forms.open(
      {
        title: part ? `Edit ${part.name}` : 'Add a part',
        fields,
        submit: part ? 'Save' : 'Add part',
        icon: part ? undefined : 'add',
        done: part ? 'Part saved.' : 'Part added. Receive stock to use it.',
        save: (v: FormValues) =>
          this.api.save(part?.id ?? null, { active: true, ...v } as PartInput),
      },
      this.refresh,
    );
  }
}
