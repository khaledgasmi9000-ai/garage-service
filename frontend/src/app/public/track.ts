import { Component, OnInit, inject, input } from '@angular/core';
import { PublicApi } from '../core/api';
import { Tracking } from '../core/models';
import { Actions, loader, refreshEvery } from '../core/ui';
import { Forms } from '../shared/form-dialog';
import { RepairView } from '../shared/repair-view';

@Component({
  imports: [RepairView],
  templateUrl: './track.html',
})
export class Track implements OnInit {
  readonly token = input.required<string>();
  private readonly api = inject(PublicApi);
  private readonly forms = inject(Forms);
  protected readonly actions = inject(Actions);
  protected readonly shop = this.api.shop;
  protected readonly data = loader(() => this.api.track(this.token()));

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
      this.api.approve(this.token(), revision),
      'Quote approved. We are getting to work.',
      (t: Tracking) => this.data.value.set(t),
      () => this.data.reload(),
    );
  }

  protected refuse(revision: number) {
    this.forms.open(
      {
        title: 'Refuse this quote?',
        text: 'The repair will not be done, and you can collect your car.',
        fields: [{ key: 'reason', label: 'Reason', type: 'textarea', optional: true }],
        submit: 'Refuse the quote',
        done: 'Quote refused.',
        save: (v) => this.api.refuse(this.token(), revision, v['reason'] ?? ''),
      },
      (t) => this.data.value.set(t),
    );
  }
}
