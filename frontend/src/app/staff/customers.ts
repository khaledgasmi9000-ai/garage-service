import { Component, inject } from '@angular/core';
import { MatDialog } from '@angular/material/dialog';
import { MatInputModule } from '@angular/material/input';
import { BillingApi, WorkshopApi } from '../core/api';
import { Company, Customer, CustomerInput } from '../core/models';
import { Actions, tableSearch } from '../core/ui';
import { Field, FormValues, Forms } from '../shared/form-dialog';
import { Icon } from '../shared/icon';
import { Pager } from '../shared/pager';
import { RowAction, RowActions } from '../shared/row-actions';
import { SearchBar } from '../shared/search-bar';
import { CustomerDialog } from './customer-dialog';

const companyFields = (company: Company | null, showIf?: Field['showIf']): Field[] => [
  { key: 'companyName', label: 'Company name', value: company?.name, showIf },
  { key: 'taxNumber', label: 'Tax number', value: company?.taxNumber, showIf },
  { key: 'address', label: 'Address', value: company?.address, showIf },
];

const toInput = (v: FormValues, isCompany: boolean): CustomerInput => ({
  fullName: v['fullName'],
  phone: v['phone'],
  email: v['email'],
  company: isCompany
    ? { name: v['companyName'], taxNumber: v['taxNumber'], address: v['address'] }
    : null,
});

@Component({
  imports: [Icon, MatInputModule, Pager, RowActions, SearchBar],
  template: `
    <div class="page">
      <div class="page-head">
        <h1>Customers</h1>
        <button class="btn" type="button" (click)="addCompany()">
          <app-icon name="add" />Add a company
        </button>
      </div>
      <div class="panel stack">
        <app-search-bar [search]="search">
          <div class="filters">
            <mat-form-field>
              <mat-label>Search by name, company, phone or number plate</mat-label>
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
                      {{ c.company?.name ?? c.fullName }}
                    </button>
                    @if (c.company) {
                      <small>Company, contact: {{ c.fullName }}</small>
                    }
                  </td>
                  <td class="nowrap">{{ c.phone }}</td>
                  <td>{{ c.email }}</td>
                  <td class="num">{{ c.vehicleCount }}</td>
                  <td class="actions">
                    <app-row-actions
                      [actions]="actionsFor(c)"
                      [of]="c.company?.name ?? c.fullName"
                    />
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
  private readonly billing = inject(BillingApi);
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
      ...(customer.company
        ? [
            {
              label: 'Invoicing',
              icon: 'invoice' as const,
              run: () => this.invoicing(customer.id, customer.company!.name),
            },
          ]
        : []),
    ];
  }

  private invoicing(id: number, name: string) {
    this.actions.run(this.billing.client(id), '', ({ mode }) =>
      this.forms.open({
        title: `Invoices of ${name}`,
        text: 'A change applies to the repairs finished from now on. Those already waiting stay on the monthly invoice.',
        fields: [
          {
            key: 'mode',
            label: 'Invoices',
            type: 'select',
            value: mode,
            options: [
              { value: 'PER_REPAIR', label: 'One per repair, when it is finished' },
              { value: 'MONTHLY', label: 'One per month, for all the repairs' },
            ],
          },
        ],
        submit: 'Save',
        done: 'Invoicing changed.',
        save: (v) => this.billing.changeClient(id, v['mode']),
      }),
    );
  }

  /** This page, and the API behind it, are only open to managers. */
  private edit(customer: Customer) {
    this.forms.open(
      {
        title: `Edit ${customer.company?.name ?? customer.fullName}`,
        text: 'If you change the email, repairs in progress get a new private link at the new address. The old link stops working.',
        fields: [
          {
            key: 'isCompany',
            label: 'Type of customer',
            type: 'select',
            value: !!customer.company,
            options: [
              { value: false, label: 'Individual' },
              { value: true, label: 'Company' },
            ],
            hint: 'The accounts of a company see all the past repairs of this customer',
          },
          ...companyFields(customer.company, (v) => v['isCompany']),
          { key: 'fullName', label: 'Full name of the contact', value: customer.fullName },
          { key: 'phone', label: 'Phone', type: 'tel', value: customer.phone },
          { key: 'email', label: 'Email', type: 'email', value: customer.email },
        ],
        submit: 'Save client',
        done: 'Client saved.',
        save: (v) => this.api.changeCustomer(customer.id, toInput(v, v['isCompany'])),
      },
      () => this.search.reload(),
    );
  }

  /** An individual is added at check-in. A company needs a record before its accounts are created. */
  protected addCompany() {
    this.forms.open(
      {
        title: 'Add a company',
        text: 'Its accounts are then created in Keycloak, with the company number shown on its page.',
        fields: [
          ...companyFields(null),
          { key: 'fullName', label: 'Full name of the contact' },
          { key: 'phone', label: 'Phone', type: 'tel' },
          { key: 'email', label: 'Email', type: 'email' },
        ],
        submit: 'Add company',
        icon: 'add',
        done: 'Company added.',
        save: (v) => this.api.addCompany(toInput(v, true)),
      },
      (company) => {
        this.search.reload();
        this.open(company.id);
      },
    );
  }

  protected open(id: number) {
    this.actions.run(this.api.customer(id), '', (data) =>
      this.dialog.open(CustomerDialog, { data, width: '560px', maxWidth: '95vw' }),
    );
  }
}
