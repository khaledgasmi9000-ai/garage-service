import { Component, inject } from '@angular/core';
import { MatDialog } from '@angular/material/dialog';
import { MatInputModule } from '@angular/material/input';
import { WorkshopApi } from '../core/api';
import { Customer, CustomerInput } from '../core/models';
import { Actions, tableSearch } from '../core/ui';
import { Forms } from '../shared/form-dialog';
import { Pager } from '../shared/pager';
import { RowAction, RowActions } from '../shared/row-actions';
import { SearchBar } from '../shared/search-bar';
import { CustomerDialog } from './customer-dialog';

@Component({
  imports: [MatInputModule, Pager, RowActions, SearchBar],
  template: `
    <div class="page">
      <div class="page-head"><h1>Customers</h1></div>
      <div class="panel stack">
        <app-search-bar [search]="search">
          <div class="filters">
            <mat-form-field>
              <mat-label>Search by name, phone or number plate</mat-label>
              <input
                matInput
                type="search"
                [disabled]="!search.editing()"
                [value]="search.filters().text"
                (input)="search.set({ text: $any($event.target).value })"
              />
            </mat-form-field>
          </div>
        </app-search-bar>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th scope="col">Client</th>
                <th scope="col">Phone</th>
                <th scope="col">Email</th>
                <th scope="col" class="num">Cars</th>
                <th scope="col"><span class="hidden-field">Actions</span></th>
              </tr>
            </thead>
            <tbody>
              @for (c of search.rows(); track c.id) {
                <tr class="link">
                  <td>
                    <button class="as-link" type="button" (click)="open(c.id)">
                      {{ c.fullName }}
                    </button>
                  </td>
                  <td class="nowrap">{{ c.phone }}</td>
                  <td>{{ c.email }}</td>
                  <td class="num">{{ c.vehicleCount }}</td>
                  <td class="actions">
                    <app-row-actions [actions]="actionsFor(c)" [of]="c.fullName" />
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="5" class="empty">
                    @if (search.rows()) {
                      No customer found. Customers are added when their car is checked in.
                    }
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
export class Customers {
  private readonly api = inject(WorkshopApi);
  private readonly actions = inject(Actions);
  private readonly dialog = inject(MatDialog);
  private readonly forms = inject(Forms);
  protected readonly search = tableSearch(
    () => ({ text: '' }),
    ({ text }, page) => this.api.customers(text, page),
  );

  protected actionsFor(customer: Customer): RowAction[] {
    return [
      { label: 'View', icon: 'view', run: () => this.open(customer.id) },
      { label: 'Edit', icon: 'edit', run: () => this.edit(customer) },
    ];
  }

  /** This page, and the API behind it, are only open to managers. */
  private edit(customer: Customer) {
    this.forms.open(
      {
        title: `Edit ${customer.fullName}`,
        text: 'If you change the email, repairs in progress get a new private link at the new address. The old link stops working.',
        fields: [
          { key: 'fullName', label: 'Full name', value: customer.fullName },
          { key: 'phone', label: 'Phone', type: 'tel', value: customer.phone },
          { key: 'email', label: 'Email', type: 'email', value: customer.email },
        ],
        submit: 'Save client',
        done: 'Client saved.',
        save: (v) => this.api.changeCustomer(customer.id, v as CustomerInput),
      },
      () => this.search.reload(),
    );
  }

  protected open(id: number) {
    this.actions.run(this.api.customer(id), '', (data) =>
      this.dialog.open(CustomerDialog, { data, width: '560px', maxWidth: '95vw' }),
    );
  }
}
