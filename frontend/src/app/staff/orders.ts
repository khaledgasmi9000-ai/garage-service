import { DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { WorkshopApi } from '../core/api';
import { Auth } from '../core/auth';
import { refreshEvery, tableSearch } from '../core/ui';
import { Pager } from '../shared/pager';
import { Plate } from '../shared/plate';
import { RowAction, RowActions } from '../shared/row-actions';
import { SearchBar } from '../shared/search-bar';
import { STAGES, Status } from '../shared/status';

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
      <div class="page-head">
        <h1>{{ auth.isManager() ? 'Repairs' : 'My repairs' }}</h1>
      </div>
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
                @if (auth.isManager()) {
                  <th scope="col">Client</th>
                  <th scope="col">Mechanic</th>
                }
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
                  <td class="work">{{ o.title }}</td>
                  @if (auth.isManager()) {
                    <td>{{ o.customerName }}</td>
                    <td [class.error]="!o.mechanicName">{{ o.mechanicName ?? 'Not assigned' }}</td>
                  }
                  <td><app-status [value]="o.status" /></td>
                  <td class="nowrap">{{ o.updatedAt | date: 'd MMM, HH:mm' }}</td>
                  <td class="actions">
                    <app-row-actions [actions]="actionsFor(o.id)" [of]="o.number" />
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="8" class="empty">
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
  styles: `
    .work {
      min-width: 160px;
    }
  `,
})
export class Orders {
  protected readonly auth = inject(Auth);
  private readonly api = inject(WorkshopApi);
  private readonly router = inject(Router);
  private readonly stage = inject(ActivatedRoute).snapshot.queryParamMap.get('stage');
  protected readonly labels = STAGES.map((f) => f.label);
  protected readonly search = tableSearch(
    // No stage chosen means all of them.
    () => ({ text: '', stages: [] as string[] }),
    ({ text, stages }, page) =>
      this.api.orders(
        text,
        STAGES.filter((f) => !stages.length || stages.includes(f.label)).flatMap((f) => f.statuses),
        page,
      ),
    // The dashboard opens this page on one stage.
    this.labels.includes(this.stage ?? '') ? { stages: [this.stage!] } : {},
  );

  constructor() {
    refreshEvery(10_000, () => this.search.reload());
  }

  protected actionsFor(id: number): RowAction[] {
    return [
      {
        label: 'View repair',
        icon: 'view',
        run: () => this.router.navigate(['/staff/orders', id]),
      },
    ];
  }
}
