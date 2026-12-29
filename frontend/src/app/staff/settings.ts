import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatInputModule } from '@angular/material/input';
import { PublicApi, WorkshopApi } from '../core/api';
import { Actions } from '../core/ui';

@Component({
  imports: [ReactiveFormsModule, MatInputModule],
  template: `
    <div class="page">
      <div class="page-head"><h1>Settings</h1></div>
      <form class="panel stack" [formGroup]="form" (ngSubmit)="save()">
        <h2>The shop</h2>
        <p class="muted">Shown to clients and printed on the invoices.</p>
        <mat-form-field>
          <mat-label>Name</mat-label>
          <input matInput formControlName="shopName" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Address</mat-label>
          <input matInput formControlName="address" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Phone</mat-label>
          <input matInput formControlName="phone" />
        </mat-form-field>
        <h2>Prices</h2>
        <p class="muted">Changes apply to new quotes only.</p>
        <div class="two">
          <mat-form-field>
            <mat-label>Tax rate (%)</mat-label>
            <input matInput type="number" step="any" formControlName="taxRate" />
          </mat-form-field>
          <mat-form-field>
            <mat-label>Labor rate per hour</mat-label>
            <input matInput type="number" step="any" formControlName="laborRate" />
          </mat-form-field>
          <mat-form-field>
            <mat-label>Currency code</mat-label>
            <input matInput formControlName="currency" maxlength="3" />
            <mat-error>Three capital letters, for example TND</mat-error>
          </mat-form-field>
        </div>
        <div>
          <button class="btn main" type="submit" [disabled]="form.invalid || actions.busy()">
            Save settings
          </button>
        </div>
      </form>
    </div>
  `,
  styles: `
    .page {
      max-width: 760px;
    }
  `,
})
export class SettingsPage {
  private readonly api = inject(WorkshopApi);
  private readonly publicApi = inject(PublicApi);
  protected readonly actions = inject(Actions);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    shopName: ['', Validators.required],
    address: ['', Validators.required],
    phone: ['', Validators.required],
    currency: ['', [Validators.required, Validators.pattern(/^[A-Z]{3}$/)]],
    taxRate: [0, [Validators.required, Validators.min(0), Validators.max(100)]],
    laborRate: [0, [Validators.required, Validators.min(0)]],
  });

  constructor() {
    this.actions.run(this.api.settings(), '', (settings) => this.form.patchValue(settings));
  }

  protected save() {
    if (this.form.invalid) return;
    this.actions.run(this.api.saveSettings(this.form.getRawValue()), 'Settings saved.', () =>
      this.publicApi.loadShop().subscribe(),
    );
  }
}
