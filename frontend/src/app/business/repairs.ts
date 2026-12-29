import { DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';
import { BusinessApi } from '../core/api';
import { OrderStatus } from '../core/models';
import { refreshEvery, tableSearch } from '../core/ui';
import { Pager } from '../shared/pager';
import { Plate } from '../shared/plate';
import { RowAction, RowActions } from '../shared/row-actions';
import { SearchBar } from '../shared/search-bar';
import { Status } from '../shared/status';

const STAGES: { label: string; statuses: OrderStatus[] }[] = [
  { label: 'To approve', statuses: ['AWAITING_APPROVAL'] },
  {
    label: 'In progress',
    statuses: [
      'RECEIVED',
      'DIAGNOSED',
      'APPROVED',
      'WAITING_PARTS',
      'READY_FOR_REPAIR',
      'IN_PROGRESS',
    ],
  },
  { label: 'Ready to collect', statuses: ['COMPLETED'] },
  { label: 'Finished', statuses: ['DELIVERED', 'REFUSED', 'CANCELLED'] },
];

@Component({
  imports: [
    DatePipe,
    RouterLink,
    MatInputModule,
    MatSelectModule,
    Pager,
    Plate,
    RowActions,
    SearchBar,
    Status,
  ],
  template: `
    <div class="page">
      <div class="page-head"><h1>Repairs</h1></div>
      <div class="panel stack">
        <app-search-bar [search]="search">
          <div class="filters">
            <mat-form-field>
              <mat-label>Search by order number or number plate</mat-label>
              <input
                matInput
                type="search"
                [disabled]="!search.editing()"
                [value]="search.filters().text"
                (input)="search.set({ text: $any($event.target).value })"
              />
            </mat-form-field>
            <mat-form-field floatLabel="always">
              <mat-label>Status</mat-label>
              <mat-select
                multiple
                placeholder="All statuses"
                [disabled]="!search.editing()"
                [value]="search.filters().stages"
                (selectionChange)="search.set({ stages: $event.value })"
              >
                @for (label of labels; track label) {
                  <mat-option [value]="label">{{ label }}</mat-option>
                }
              </mat-select>
            </mat-form-field>
          </div>
        </app-search-bar>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th scope="col">Order</th>
                <th scope="col">Car</th>
                <th scope="col">Work</th>
                <th scope="col">Booked by</th>
                <th scope="col">Status</th>
                <th scope="col">Last change</th>
                <th scope="col"><span class="hidden-field">Actions</span></th>
              </tr>
            </thead>
            <tbody>
              @for (o of search.rows(); track o.id) {
                <tr class="link">
                  <td class="nowrap">
                    <a [routerLink]="[o.id]">{{ o.number }}</a>
                  </td>
                  <td>
                    <app-plate [number]="o.plateNumber" /><small>{{ o.vehicle }}</small>
                  </td>
                  <td>{{ o.title }}</td>
                  <td>{{ o.bookedBy }}</td>
                  <td><app-status [value]="o.status" [forCompany]="true" /></td>
                  <td class="nowrap">{{ o.updatedAt | date: 'd MMM y, HH:mm' }}</td>
                  <td class="actions">
                    <app-row-actions [actions]="actionsFor(o.id)" [of]="o.number" />
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="7" class="empty">
                    {{ search.rows() ? 'No repair matches.' : '' }}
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
export class CompanyRepairs {
  private readonly api = inject(BusinessApi);
  private readonly router = inject(Router);
  protected readonly labels = STAGES.map((s) => s.label);
  protected readonly search = tableSearch(
    () => ({ text: '', stages: [] as string[] }),
    ({ text, stages }, page) =>
      this.api.orders(
        text,
        STAGES.filter((s) => stages.includes(s.label)).flatMap((s) => s.statuses),
        page,
      ),
  );

  constructor() {
    refreshEvery(15_000, () => this.search.reload());
  }

  protected actionsFor(id: number): RowAction[] {
    return [
      {
        label: 'View repair',
        icon: 'view',
        run: () => this.router.navigate(['/business/repairs', id]),
      },
    ];
  }
}
