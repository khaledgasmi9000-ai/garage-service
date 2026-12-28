import { Component, computed, inject, signal } from '@angular/core';
import { MatDialog } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { PublicApi } from '../core/api';
import { loader } from '../core/ui';
import { MoneyPipe } from '../shared/money';
import { BookingChoice, BookingDialog } from './booking-dialog';

@Component({
  imports: [MoneyPipe],
  templateUrl: './home.html',
  styleUrl: './home.scss',
})
export class Home {
  private readonly api = inject(PublicApi);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  protected readonly services = loader(() => this.api.services());

  /** Several services can be combined. A diagnosis is booked on its own. */
  private readonly selectedIds = signal<number[]>([]);
  protected readonly diagnosis = signal(false);
  protected readonly selected = computed(
    () => this.services.value()?.filter((s) => this.selectedIds().includes(s.id)) ?? [],
  );
  protected readonly total = computed(() => this.selected().reduce((sum, s) => sum + s.price, 0));
  protected readonly nothingChosen = signal(false);

  constructor() {
    this.services.reload();
  }

  protected isSelected(id: number) {
    return this.selectedIds().includes(id);
  }

  protected toggle(id: number) {
    this.selectedIds.update((ids) =>
      ids.includes(id) ? ids.filter((i) => i !== id) : [...ids, id],
    );
    this.diagnosis.set(false);
    this.nothingChosen.set(false);
  }

  protected toggleDiagnosis() {
    this.diagnosis.update((on) => !on);
    this.selectedIds.set([]);
    this.nothingChosen.set(false);
  }

  protected approve() {
    if (!this.diagnosis() && !this.selected().length) {
      this.nothingChosen.set(true);
      return;
    }
    const data: BookingChoice = { services: this.selected(), total: this.total() };
    this.dialog
      // A click outside must not erase a half-filled form.
      .open(BookingDialog, { data, width: '620px', maxWidth: '95vw', disableClose: true })
      .afterClosed()
      .subscribe((sent) => {
        if (sent) this.router.navigate(['/booking-sent']);
      });
  }
}
