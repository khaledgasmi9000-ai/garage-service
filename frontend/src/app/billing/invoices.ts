import { DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { MatInputModule } from '@angular/material/input';
import { Router, RouterLink } from '@angular/router';
import { BillingApi } from '../core/api';
import { Auth } from '../core/auth';
import { InvoiceSummary } from '../core/models';
import { Actions, dayEnd, dayStart, saveFile, tableSearch } from '../core/ui';
import { MoneyPipe } from '../shared/money';
import { Pager } from '../shared/pager';
import { Plate } from '../shared/plate';
import { RowAction, RowActions } from '../shared/row-actions';
import { SearchBar } from '../shared/search-bar';

@Component({
  imports: [DatePipe, RouterLink, MatInputModule, MoneyPipe, Pager, Plate, RowActions, SearchBar],
  template: `
    <div class="page">
      <div class="page-head"><h1>Invoices</h1></div>
      <div class="panel stack">
        <app-search-bar [search]="search">
          <div class="filters">
            <mat-form-field>
              <mat-label
                >Search by invoice, repair{{ company ? '' : ', client' }} or number plate</mat-label
              >
              <input
                matInput
                type="search"
                [disabled]="!search.editing()"
                [value]="search.filters().text"
                (input)="search.set({ text: $any($event.target).value })"
              />
            </mat-form-field>
            <mat-form-field>
              <mat-label>From</mat-label>
              <input
                matInput
                type="date"
                [disabled]="!search.editing()"
                [max]="search.filters().to"
                [value]="search.filters().from"
                (change)="search.set({ from: $any($event.target).value })"
              />
            </mat-form-field>
            <mat-form-field>
              <mat-label>To</mat-label>
              <input
                matInput
                type="date"
                [disabled]="!search.editing()"
                [min]="search.filters().from"
                [value]="search.filters().to"
                (change)="search.set({ to: $any($event.target).value })"
              />
            </mat-form-field>
          </div>
        </app-search-bar>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th scope="col">Number</th>
                <th scope="col">Date</th>
                @if (!company) {
                  <th scope="col">Client</th>
                }
                <th scope="col">Car</th>
                <th scope="col" class="num">Total</th>
                <th scope="col"><span class="hidden-field">Actions</span></th>
              </tr>
            </thead>
            <tbody>
              @for (i of search.rows(); track i.id) {
                <tr class="link">
                  <td>
                    <a [routerLink]="[i.id]">{{ i.number }}</a>
                  </td>
                  <td>{{ i.issuedAt | date: 'd MMM y' }}</td>
                  @if (!company) {
                    <td>{{ i.customerName }}</td>
                  }
                  <td>
                    @if (i.plateNumber) {
                      <app-plate [number]="i.plateNumber" />
                    } @else {
                      {{ i.month + '-01' | date: 'MMMM y' }}
                      <small>{{ i.repairs }} {{ i.repairs === 1 ? 'repair' : 'repairs' }}</small>
                    }
                  </td>
                  <td class="num">{{ i.total | money }}</td>
                  <td class="actions">
                    <app-row-actions [actions]="actionsFor(i)" [of]="i.number" />
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td [attr.colspan]="company ? 5 : 6" class="empty">
                    {{ search.rows() ? 'No invoice matches.' : '' }}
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
  styles: `
    @media (min-width: 621px) {
      .filters {
        grid-template-columns: minmax(0, 460px) repeat(2, minmax(0, 180px));
      }
    }
  `,
})
export class Invoices {
  private readonly api = inject(BillingApi);
  private readonly router = inject(Router);
  private readonly actions = inject(Actions);
  protected readonly company = !!inject(Auth).companyUser();
  protected readonly search = tableSearch(
    () => ({ text: '', from: '', to: '' }),
    ({ text, from, to }, page) => this.api.invoices(text, dayStart(from), dayEnd(to), page),
  );

  protected actionsFor(invoice: InvoiceSummary): RowAction[] {
    return [
      {
        label: 'View invoice',
        icon: 'view',
        run: () =>
          this.router.navigate([
            this.company ? '/business/invoices' : '/staff/invoices',
            invoice.id,
          ]),
      },
      {
        label: 'Download PDF',
        icon: 'download',
        run: () =>
          this.actions.run(this.api.invoicePdf(invoice.id), '', (file) =>
            saveFile(file, `${invoice.number}.pdf`),
          ),
      },
    ];
  }
}
