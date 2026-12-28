import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatInputModule } from '@angular/material/input';
import { PublicApi } from '../core/api';
import { PublicService } from '../core/models';
import { errorMessage, toLocalInput } from '../core/ui';
import { MoneyPipe } from '../shared/money';

/** No service means a diagnosis. */
export interface BookingChoice {
  services: PublicService[];
  total: number;
}

/** Second step of the booking: the car, the client and the preferred date. */
@Component({
  imports: [ReactiveFormsModule, MatDialogModule, MatInputModule, MoneyPipe],
  templateUrl: './booking-dialog.html',
  styles: `
    h3 {
      margin-top: 6px;
      color: var(--ink);
    }
    .chosen {
      display: grid;
      grid-template-columns: minmax(0, 1fr) auto;
      gap: 4px 16px;
      padding: 14px 18px;
      border-radius: 8px;
      background: var(--ground);
      color: var(--ink);
    }
    .chosen strong {
      font: 700 1.3rem/1.4 var(--head);
    }
    .plate-field {
      grid-column: 1 / -1;
    }
    mat-dialog-actions {
      gap: 8px;
      padding: 12px 24px 20px;
    }
  `,
})
export class BookingDialog {
  protected readonly choice = inject<BookingChoice>(MAT_DIALOG_DATA);
  protected readonly diagnosis = !this.choice.services.length;
  protected readonly earliest = toLocalInput(new Date());
  protected readonly saving = signal(false);
  protected readonly error = signal('');
  private readonly api = inject(PublicApi);
  private readonly ref = inject(MatDialogRef);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    problem: ['', [Validators.maxLength(1000), ...(this.diagnosis ? [Validators.required] : [])]],
    plateNumber: ['', [Validators.required, Validators.maxLength(20)]],
    make: ['', [Validators.required, Validators.maxLength(40)]],
    model: ['', [Validators.required, Validators.maxLength(40)]],
    contactName: ['', [Validators.required, Validators.maxLength(80)]],
    contactPhone: ['', [Validators.required, Validators.pattern(/^\+?[\d\s().-]{8,20}$/)]],
    contactEmail: ['', [Validators.required, Validators.email, Validators.maxLength(120)]],
    preferredAt: ['', Validators.required],
    website: [''],
  });

  protected send() {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving()) return;
    const value = this.form.getRawValue();
    this.saving.set(true);
    this.api
      .book({
        ...value,
        type: this.diagnosis ? 'DIAGNOSIS' : 'FIXED_PRICE',
        serviceIds: this.choice.services.map((s) => s.id),
        preferredAt: new Date(value.preferredAt).toISOString(),
      })
      .subscribe({
        next: () => this.ref.close(true),
        error: (e) => {
          this.saving.set(false);
          this.error.set(errorMessage(e));
        },
      });
  }
}
