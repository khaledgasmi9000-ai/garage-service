import { Component, OnInit, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { BusinessApi } from '../core/api';
import { Actions, loader, refreshEvery } from '../core/ui';
import { Forms } from '../shared/form-dialog';
import { RepairView } from '../shared/repair-view';

@Component({
  imports: [RepairView, RouterLink],
  template: `
    <p class="page back"><a routerLink="/business/repairs">Back to the repairs</a></p>
    @if (data.value(); as t) {
      <app-repair-view [t]="t" (approved)="approve($event)" (refused)="refuse($event)" />
    } @else {
      <p class="page">{{ data.error() || 'Loading the repair…' }}</p>
    }
  `,
  styles: `
    .back {
      padding-bottom: 0;
    }
  `,
})
export class CompanyRepair implements OnInit {
  readonly id = input.required<string>();
  private readonly api = inject(BusinessApi);
  private readonly actions = inject(Actions);
  private readonly forms = inject(Forms);
  protected readonly data = loader(() => this.api.order(Number(this.id())));

  constructor() {
    refreshEvery(10_000, () => {
      if (!this.actions.busy()) this.data.reload();
    });
  }

  ngOnInit() {
    this.data.reload();
  }

  protected approve(revision: number) {
    this.actions.run(
      this.api.approve(Number(this.id()), revision),
      'Quote approved. We are getting to work.',
      (t) => this.data.value.set(t),
      () => this.data.reload(),
    );
  }

  protected refuse(revision: number) {
    this.forms.open(
      {
        title: 'Refuse this quote?',
        text: 'The repair will not be done, and you can collect the car.',
        fields: [{ key: 'reason', label: 'Reason', type: 'textarea', optional: true }],
        submit: 'Refuse the quote',
        done: 'Quote refused.',
        save: (v) => this.api.refuse(Number(this.id()), revision, v['reason'] ?? ''),
      },
      (t) => this.data.value.set(t),
    );
  }
}
