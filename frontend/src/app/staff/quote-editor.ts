import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { switchMap } from 'rxjs';
import { InventoryApi, WorkshopApi } from '../core/api';
import { Auth } from '../core/auth';
import { OrderDetail, QuoteDraft } from '../core/models';
import { Actions, loader } from '../core/ui';
import { Icon } from '../shared/icon';
import { MoneyPipe } from '../shared/money';
import { RowAction, RowActions } from '../shared/row-actions';

type Draft = QuoteDraft['lines'][number];

/** Diagnosis and quote in one form: the mechanic writes what is wrong, then what it takes. */
@Component({
  selector: 'app-quote-editor',
  imports: [FormsModule, Icon, MatInputModule, MatSelectModule, MoneyPipe, RowActions],
  template: `
    <mat-form-field>
      <mat-label>What is wrong with the car?</mat-label>
      <textarea
        matInput
        rows="3"
        [ngModel]="diagnosis()"
        (ngModelChange)="diagnosis.set($event); changed.set(true)"
      ></textarea>
      <mat-hint>The client reads this text with the quote</mat-hint>
    </mat-form-field>

    <h3>Parts and labor</h3>
    @for (line of lines(); track $index) {
      <div class="line">
        @if (line.type === 'LABOR') {
          <input
            aria-label="Work description"
            [ngModel]="line.description"
            (ngModelChange)="update($index, { description: $event })"
          />
        } @else {
          <span>{{ line.description }}</span>
        }
        <label>
          <input
            type="number"
            [min]="line.type === 'PART' ? 1 : 0.25"
            [step]="line.type === 'PART' ? 1 : 0.25"
            [attr.aria-label]="line.type === 'PART' ? 'Quantity' : 'Hours'"
            [ngModel]="line.quantity"
            (ngModelChange)="update($index, { quantity: $event })"
          />{{ line.type === 'PART' ? '×' : 'h ×' }}
        </label>
        @if (line.type === 'LABOR') {
          <input
            type="number"
            min="0"
            step="any"
            aria-label="Hourly rate"
            [ngModel]="line.unitPrice"
            (ngModelChange)="update($index, { unitPrice: $event })"
          />
        } @else {
          <span class="num">{{ line.unitPrice | money }}</span>
        }
        <strong class="num">{{ line.quantity * line.unitPrice | money }}</strong>
        <app-row-actions [actions]="removeAction($index)" [of]="line.description" />
      </div>
    } @empty {
      <p class="muted">Add the parts and hours this repair needs.</p>
    }

    <div class="add">
      <mat-form-field>
        <mat-label>Add a part</mat-label>
        <mat-select
          [value]="null"
          (selectionChange)="addPart($event.value); $event.source.value = null"
        >
          @for (p of parts.value()?.content; track p.id) {
            @if (p.active) {
              <mat-option [value]="p.id">
                {{ p.name }}, {{ p.available > 0 ? p.available + ' available' : 'out of stock' }}
              </mat-option>
            }
          }
        </mat-select>
      </mat-form-field>
      <button class="btn" type="button" (click)="addLabor()">
        <app-icon name="add" />Add labor
      </button>
    </div>

    <p class="total">
      Total with {{ taxRate() }}% tax <strong>{{ total() | money }}</strong>
    </p>
    <div class="row end">
      <button
        class="btn"
        type="button"
        [disabled]="!valid() || actions.busy()"
        (click)="save(false)"
      >
        Save draft
      </button>
      <button
        class="btn main"
        type="button"
        [disabled]="!valid() || !lines().length || actions.busy()"
        (click)="save(true)"
      >
        Send quote to client
      </button>
    </div>
  `,
  styles: `
    :host {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: 14px;
    }
    .line {
      display: grid;
      grid-template-columns: minmax(0, 1fr) auto 110px 120px auto;
      align-items: center;
      gap: 6px 12px;
      padding-bottom: 10px;
      border-bottom: 1px solid var(--line);
    }
    .line input {
      width: 100%;
      min-height: 42px;
      padding: 0 10px;
      border: 1px solid #8b9094;
      border-radius: 5px;
      background: #fff;
      color: inherit;
      font: inherit;
    }
    .line label {
      display: flex;
      align-items: center;
      gap: 6px;
    }
    .line label input {
      width: 76px;
    }
    .add {
      display: grid;
      grid-template-columns: minmax(0, 1fr) auto;
      align-items: center;
      gap: 12px;
    }
    .total {
      text-align: right;
    }
    .total strong {
      margin-left: 14px;
      font: 700 1.5rem/1.2 var(--head);
    }
    .end {
      justify-content: flex-end;
    }
    @media (max-width: 720px) {
      .line {
        grid-template-columns: auto minmax(0, 1fr) auto;
      }
      .line > :first-child {
        grid-column: 1 / -1;
      }
      .line button {
        grid-column: 1 / -1;
        justify-self: end;
      }
    }
  `,
})
export class QuoteEditor implements OnInit {
  readonly order = input.required<OrderDetail>();
  readonly saved = output<OrderDetail>();

  private readonly api = inject(WorkshopApi);
  private readonly inventory = inject(InventoryApi);
  private readonly auth = inject(Auth);
  protected readonly actions = inject(Actions);
  protected readonly parts = loader(() => this.inventory.allParts());
  private readonly settings = loader(() => this.api.settings());

  protected readonly diagnosis = signal('');
  protected readonly lines = signal<Draft[]>([]);
  readonly changed = signal(false);
  protected readonly taxRate = computed(() => this.settings.value()?.taxRate ?? 0);
  protected readonly total = computed(() => {
    const beforeTax = this.lines().reduce((sum, l) => sum + l.quantity * l.unitPrice, 0);
    return beforeTax * (1 + this.taxRate() / 100);
  });
  protected readonly valid = computed(
    () =>
      !!this.diagnosis().trim() &&
      this.lines().every((l) => l.description.trim() && l.quantity > 0 && l.unitPrice >= 0),
  );

  constructor() {
    this.parts.reload();
    this.settings.reload();
  }

  ngOnInit() {
    this.diagnosis.set(this.order().diagnosis);
    this.lines.set(this.order().quote?.lines.map((l) => ({ ...l })) ?? []);
  }

  protected addPart(id: number | null) {
    const part = this.parts.value()?.content.find((p) => p.id === id);
    if (!part) return;
    const existing = this.lines().findIndex((l) => l.partId === id);
    if (existing >= 0) {
      this.update(existing, { quantity: this.lines()[existing].quantity + 1 });
      return;
    }
    this.add({
      type: 'PART',
      partId: part.id,
      description: part.name,
      quantity: 1,
      unitPrice: part.unitPrice,
    });
  }

  protected addLabor() {
    this.add({
      type: 'LABOR',
      partId: null,
      description: 'Labor',
      quantity: 1,
      unitPrice: this.settings.value()?.laborRate ?? 0,
    });
  }

  private add(line: Draft) {
    this.lines.update((lines) => [...lines, line]);
    this.changed.set(true);
  }

  protected update(index: number, change: Partial<Draft>) {
    this.lines.update((lines) => lines.map((l, i) => (i === index ? { ...l, ...change } : l)));
    this.changed.set(true);
  }

  protected removeAction(index: number): RowAction[] {
    return [{ label: 'Remove', icon: 'remove', run: () => this.remove(index) }];
  }

  protected remove(index: number) {
    this.lines.update((lines) => lines.filter((_, i) => i !== index));
    this.changed.set(true);
  }

  protected save(send: boolean) {
    const { id } = this.order();
    const draft: QuoteDraft = { diagnosis: this.diagnosis(), lines: this.lines() };
    const saving =
      this.auth.user()?.role === 'MECHANIC'
        ? this.api.submitDiagnosis(id, draft)
        : this.api.changeQuote(id, draft);
    this.actions.run(
      send ? saving.pipe(switchMap(() => this.api.act(id, 'quote/send'))) : saving,
      send ? 'Quote sent to the client.' : 'Draft saved.',
      (order) => {
        this.changed.set(false);
        this.saved.emit(order);
      },
    );
  }
}
