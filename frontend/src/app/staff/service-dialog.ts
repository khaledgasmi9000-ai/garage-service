import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { InventoryApi, WorkshopApi } from '../core/api';
import { ServiceOffering } from '../core/models';
import { Actions, loader } from '../core/ui';
import { RowAction, RowActions } from '../shared/row-actions';

type Draft = Omit<ServiceOffering, 'id' | 'price'> & { id: number | null; price: number | null };

/** Creates or edits a fixed-price service. Opened with the service, or null for a new one. */
@Component({
  imports: [FormsModule, MatDialogModule, MatInputModule, MatSelectModule, RowActions],
  template: `
    <h2 mat-dialog-title>{{ d.id === null ? 'New service' : 'Edit service' }}</h2>
    <form #f="ngForm" (ngSubmit)="f.valid && save(d)">
      <mat-dialog-content class="stack">
        <mat-form-field>
          <mat-label>Name</mat-label>
          <input matInput name="name" required [(ngModel)]="d.name" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Description for clients</mat-label>
          <input matInput name="description" [(ngModel)]="d.description" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Price, tax included</mat-label>
          <input
            matInput
            type="number"
            step="any"
            min="1"
            name="price"
            required
            [(ngModel)]="d.price"
          />
        </mat-form-field>
        <h3>Parts used</h3>
        @for (p of d.parts; track p.partId) {
          <div class="part">
            <span>{{ p.partName }}</span>
            <input
              type="number"
              min="1"
              step="1"
              [name]="'part' + p.partId"
              [attr.aria-label]="'Quantity of ' + p.partName"
              required
              [(ngModel)]="p.quantity"
            />
            <app-row-actions [actions]="removeAction(d, $index)" [of]="p.partName" />
          </div>
        } @empty {
          <p class="muted">No part: the repair is ready as soon as the car is checked in.</p>
        }
        <mat-form-field>
          <mat-label>Add a part</mat-label>
          <mat-select
            [value]="null"
            (selectionChange)="addPart(d, $event.value); $event.source.value = null"
          >
            @for (p of parts.value()?.content; track p.id) {
              @if (p.active) {
                <mat-option [value]="p.id">{{ p.name }}</mat-option>
              }
            }
          </mat-select>
        </mat-form-field>
        <label class="row">
          <input type="checkbox" name="active" [(ngModel)]="d.active" /> Show on the booking page
        </label>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button class="btn quiet" type="button" mat-dialog-close>Close</button>
        <button class="btn main" type="submit" [disabled]="f.invalid || actions.busy()">
          Save service
        </button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    mat-dialog-content {
      color: var(--ink);
    }
    .part {
      display: grid;
      grid-template-columns: minmax(0, 1fr) 76px auto;
      align-items: center;
      gap: 10px;
    }
    .part input {
      min-height: 42px;
      min-width: 0;
      padding: 0 10px;
      border: 1px solid #8b9094;
      border-radius: 5px;
      font: inherit;
    }
    input[type='checkbox'] {
      width: 20px;
      height: 20px;
      accent-color: var(--red);
    }
    mat-dialog-actions {
      gap: 8px;
      padding: 12px 24px 20px;
    }
  `,
})
export class ServiceDialog {
  private readonly api = inject(WorkshopApi);
  private readonly inventory = inject(InventoryApi);
  private readonly ref = inject(MatDialogRef);
  protected readonly actions = inject(Actions);
  protected readonly parts = loader(() => this.inventory.allParts());
  /** A copy, so that closing without saving changes nothing. */
  protected readonly d: Draft = structuredClone(
    inject<ServiceOffering | null>(MAT_DIALOG_DATA),
  ) ?? { id: null, name: '', description: '', price: null, active: true, parts: [] };

  constructor() {
    this.parts.reload();
  }

  protected removeAction(draft: Draft, index: number): RowAction[] {
    return [{ label: 'Remove', icon: 'remove', run: () => draft.parts.splice(index, 1) }];
  }

  protected addPart(draft: Draft, id: number | null) {
    const part = this.parts.value()?.content.find((p) => p.id === id);
    if (!part) return;
    const existing = draft.parts.find((p) => p.partId === id);
    if (existing) existing.quantity++;
    else draft.parts.push({ partId: part.id, partName: part.name, quantity: 1 });
  }

  protected save({ id, price, ...rest }: Draft) {
    this.actions.run(
      this.api.saveService(id, { ...rest, price: price ?? 0 }),
      'Service saved.',
      () => this.ref.close(true),
    );
  }
}
