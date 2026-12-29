import { DatePipe } from '@angular/common';
import { Component, computed, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { BusinessApi, PublicApi } from '../core/api';
import { Auth } from '../core/auth';
import { CompanyOrder, OrderStatus } from '../core/models';
import { Actions, loader, refreshEvery, toLocalInput } from '../core/ui';
import { FormValues, Forms } from '../shared/form-dialog';
import { Icon } from '../shared/icon';
import { Plate } from '../shared/plate';
import { RowAction, RowActions } from '../shared/row-actions';
import { STAGES, Status } from '../shared/status';

const OPEN: OrderStatus[] = STAGES.slice(0, 6).flatMap((s) => s.statuses);
const OTHER_VEHICLE = 0;

/** What waits for the company, where its cars are, and its next visits. */
@Component({
  imports: [DatePipe, RouterLink, Icon, Plate, RowActions, Status],
  template: `
    <div class="page">
      <div class="page-head">
        <h1>{{ company() }}</h1>
        <button class="btn main" type="button" (click)="book()">
          <app-icon name="add" />Book a visit
        </button>
      </div>
      @if (data.error()) {
        <p class="error" role="alert">{{ data.error() }}</p>
      }
      @if (data.value(); as d) {
        <section class="panel stack">
          <h2>Quotes to approve: {{ d.quotes.totalElements }}</h2>
          @if (d.quotes.content.length) {
            <div class="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th scope="col">Order</th>
                    <th scope="col">Car</th>
                    <th scope="col">Problem</th>
                    <th scope="col"><span class="hidden-field">Actions</span></th>
                  </tr>
                </thead>
                <tbody>
                  @for (o of d.quotes.content; track o.id) {
                    <tr class="link">
                      <td class="nowrap">
                        <a [routerLink]="['/business/repairs', o.id]">{{ o.number }}</a>
                      </td>
                      <td>
                        <app-plate [number]="o.plateNumber" /><small>{{ o.vehicle }}</small>
                      </td>
                      <td>{{ o.title }}</td>
                      <td class="actions">
                        <app-row-actions [actions]="actionsFor(o, 'View quote')" [of]="o.number" />
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          } @else {
            <p class="muted">Nothing waits for your answer.</p>
          }
        </section>

        <section class="panel stack">
          <h2>Cars in the shop: {{ d.open.totalElements }}</h2>
          @if (d.open.content.length) {
            <div class="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th scope="col">Order</th>
                    <th scope="col">Car</th>
                    <th scope="col">Work</th>
                    <th scope="col">Status</th>
                    <th scope="col"><span class="hidden-field">Actions</span></th>
                  </tr>
                </thead>
                <tbody>
                  @for (o of d.open.content; track o.id) {
                    <tr class="link">
                      <td class="nowrap">
                        <a [routerLink]="['/business/repairs', o.id]">{{ o.number }}</a>
                      </td>
                      <td>
                        <app-plate [number]="o.plateNumber" /><small>{{ o.vehicle }}</small>
                      </td>
                      <td>{{ o.title }}</td>
                      <td><app-status [value]="o.status" [forCompany]="true" /></td>
                      <td class="actions">
                        <app-row-actions [actions]="actionsFor(o, 'View repair')" [of]="o.number" />
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
            @if (d.open.totalElements > d.open.content.length) {
              <p><a routerLink="/business/repairs">See all the repairs</a></p>
            }
          } @else {
            <p class="muted">No car is in the shop.</p>
          }
        </section>

        <section class="panel stack">
          <h2>Next visits: {{ d.visits.length }}</h2>
          @if (d.visits.length) {
            <div class="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th scope="col">Date</th>
                    <th scope="col">Car</th>
                    <th scope="col">Request</th>
                    <th scope="col">Booked by</th>
                    <th scope="col">Status</th>
                  </tr>
                </thead>
                <tbody>
                  @for (v of d.visits; track v.id) {
                    <tr>
                      <td class="nowrap">
                        {{ v.scheduledAt ?? v.preferredAt | date: 'EEE d MMM, HH:mm' }}
                        <small>{{ v.scheduledAt ? '' : 'Asked for' }}</small>
                      </td>
                      <td>
                        <app-plate [number]="v.plateNumber" /><small>{{ v.vehicle }}</small>
                      </td>
                      <td>{{ v.title }}</td>
                      <td>{{ v.bookedBy }}</td>
                      <td><app-status [value]="v.status" [forCompany]="true" /></td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          } @else {
            <p class="muted">No visit is planned.</p>
          }
        </section>
      }
    </div>
  `,
  styles: `
    .panel {
      margin-bottom: 20px;
    }
  `,
})
export class Overview {
  private readonly api = inject(BusinessApi);
  private readonly publicApi = inject(PublicApi);
  private readonly user = inject(Auth).companyUser;
  private readonly forms = inject(Forms);
  private readonly actions = inject(Actions);
  private readonly router = inject(Router);
  protected readonly company = computed(() => this.user()?.companyName ?? '');
  protected readonly data = loader(() =>
    forkJoin({
      quotes: this.api.orders('', ['AWAITING_APPROVAL']),
      open: this.api.orders('', OPEN),
      visits: this.api.visits(),
    }),
  );

  constructor() {
    this.data.reload();
    refreshEvery(15_000, () => this.data.reload());
  }

  protected actionsFor(order: CompanyOrder, label: string): RowAction[] {
    return [
      {
        label,
        icon: 'view',
        run: () => this.router.navigate(['/business/repairs', order.id]),
      },
    ];
  }

  protected book() {
    const choices = forkJoin({
      services: this.publicApi.services(),
      vehicles: this.api.vehicles(),
    });
    this.actions.run(choices, '', ({ services, vehicles }) => {
      const isDiagnosis = (v: FormValues) => v['type'] === 'DIAGNOSIS';
      const isOther = (v: FormValues) => v['vehicle'] === OTHER_VEHICLE;
      const currency = this.publicApi.shop().currency;
      this.forms.open(
        {
          title: 'Book a visit',
          text: 'Prices include tax. A diagnosis is followed by a quote, and nothing is repaired before you approve it.',
          fields: [
            {
              key: 'vehicle',
              label: 'Car',
              type: 'select',
              value: vehicles[0]?.id ?? OTHER_VEHICLE,
              options: [
                ...vehicles.map((c) => ({
                  value: c.id,
                  label: `${c.plateNumber}, ${c.make} ${c.model}`,
                })),
                { value: OTHER_VEHICLE, label: 'Another car' },
              ],
            },
            { key: 'plateNumber', label: 'Number plate', showIf: isOther },
            { key: 'make', label: 'Make', showIf: isOther },
            { key: 'model', label: 'Model', showIf: isOther },
            {
              key: 'type',
              label: 'Request',
              type: 'select',
              value: 'FIXED_PRICE',
              options: [
                { value: 'FIXED_PRICE', label: 'Fixed-price services' },
                { value: 'DIAGNOSIS', label: 'Diagnosis' },
              ],
            },
            {
              key: 'serviceIds',
              label: 'Services',
              type: 'multiselect',
              showIf: (v) => !isDiagnosis(v),
              options: services.map((s) => ({
                value: s.id,
                label: `${s.name}, ${s.price.toFixed(3)} ${currency}`,
              })),
            },
            { key: 'problem', label: 'Problem', type: 'textarea', showIf: isDiagnosis },
            {
              key: 'preferredAt',
              label: 'Preferred date and time',
              type: 'datetime-local',
              value: toLocalInput(new Date(Date.now() + 86_400_000)),
              hint: 'We confirm the final time by email',
            },
            { key: 'phone', label: 'Phone', type: 'tel', value: this.user()?.phone },
          ],
          submit: 'Book',
          done: 'Request sent. We confirm the time by email.',
          save: (v) => {
            const car = vehicles.find((c) => c.id === v['vehicle']);
            return this.api.book({
              type: isDiagnosis(v) ? 'DIAGNOSIS' : 'FIXED_PRICE',
              serviceIds: v['serviceIds'] ?? [],
              problem: v['problem'] ?? '',
              plateNumber: car?.plateNumber ?? v['plateNumber'],
              make: car?.make ?? v['make'],
              model: car?.model ?? v['model'],
              preferredAt: new Date(v['preferredAt']).toISOString(),
              phone: v['phone'],
            });
          },
        },
        () => this.data.reload(),
      );
    });
  }
}
