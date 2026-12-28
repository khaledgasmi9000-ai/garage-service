import { Component, inject } from '@angular/core';
import { MatDialog } from '@angular/material/dialog';
import { WorkshopApi } from '../core/api';
import { ServiceOffering } from '../core/models';
import { tableSearch } from '../core/ui';
import { Icon } from '../shared/icon';
import { MoneyPipe } from '../shared/money';
import { Pager } from '../shared/pager';
import { RowAction, RowActions } from '../shared/row-actions';
import { ServiceDialog } from './service-dialog';

@Component({
  imports: [Icon, MoneyPipe, Pager, RowActions],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Fixed-price services</h1>
          <p class="muted">Clients book these online. Prices include tax.</p>
        </div>
        <button class="btn" type="button" (click)="open(null)">
          <app-icon name="add" />Add a service
        </button>
      </div>
      <div class="panel stack">
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th scope="col">Service</th>
                <th scope="col" class="num">Price</th>
                <th scope="col">Booking page</th>
                <th scope="col"><span class="hidden-field">Actions</span></th>
              </tr>
            </thead>
            <tbody>
              @for (s of search.rows(); track s.id) {
                <tr class="link">
                  <td>
                    <button class="as-link" type="button" (click)="open(s)">{{ s.name }}</button>
                    <small>{{ s.description }}</small>
                  </td>
                  <td class="num">{{ s.price | money }}</td>
                  <td>{{ s.active ? 'Shown' : 'Hidden' }}</td>
                  <td class="actions">
                    <app-row-actions [actions]="actionsFor(s)" [of]="s.name" />
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="4" class="empty">
                    {{
                      search.error() || (search.rows() ? 'No service yet. Add the first one.' : '')
                    }}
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
})
export class Services {
  private readonly api = inject(WorkshopApi);
  private readonly dialog = inject(MatDialog);
  /** No filter: only the pages are used. */
  protected readonly search = tableSearch(
    () => ({}),
    (_, page) => this.api.services(page),
  );

  protected actionsFor(service: ServiceOffering): RowAction[] {
    return [{ label: 'Edit', icon: 'edit', run: () => this.open(service) }];
  }

  protected open(service: ServiceOffering | null) {
    this.dialog
      .open(ServiceDialog, { data: service, width: '620px', maxWidth: '95vw', disableClose: true })
      .afterClosed()
      .subscribe((saved) => {
        if (saved) this.search.reload();
      });
  }
}
