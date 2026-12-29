import { DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';
import { forkJoin } from 'rxjs';
import { PublicApi, WorkshopApi } from '../core/api';
import { Appointment } from '../core/models';
import { Actions, dayEnd, dayStart, refreshEvery, tableSearch, toLocalInput } from '../core/ui';
import { Field, FormValues, Forms } from '../shared/form-dialog';
import { Icon } from '../shared/icon';
import { MoneyPipe } from '../shared/money';
import { Pager } from '../shared/pager';
import { Plate } from '../shared/plate';
import { RowAction, RowActions } from '../shared/row-actions';
import { SearchBar } from '../shared/search-bar';
import { Status } from '../shared/status';

const DAYS_BEFORE = 7;

@Component({
  imports: [DatePipe, Icon, MatInputModule, MoneyPipe, Pager, Plate, RowActions, SearchBar, Status],
  templateUrl: './appointments.html',
  styles: `
    .filter {
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 200px));
      gap: 12px;
    }
    .request {
      min-width: 180px;
    }
    .past {
      color: var(--muted);
    }
    @media (max-width: 560px) {
      .filter {
        grid-template-columns: repeat(2, minmax(0, 1fr));
      }
    }
  `,
})
export class Appointments {
  private readonly api = inject(WorkshopApi);
  private readonly publicApi = inject(PublicApi);
  private readonly forms = inject(Forms);
  private readonly actions = inject(Actions);
  private readonly router = inject(Router);

  /** Local dates, as written by <input type="date">. Empty means no limit. */
  protected readonly search = tableSearch(
    () => ({
      from: toLocalInput(new Date(Date.now() - DAYS_BEFORE * 86_400_000)).slice(0, 10),
      to: '',
    }),
    ({ from, to }, page) => this.api.appointments(dayStart(from), dayEnd(to), page),
  );

  constructor() {
    refreshEvery(15_000, () => this.search.reload());
  }

  protected actionsFor(a: Appointment): RowAction[] {
    switch (a.status) {
      case 'REQUESTED':
        return [
          { label: 'Confirm', icon: 'confirm', run: () => this.confirm(a) },
          { label: 'Reject', icon: 'reject', run: () => this.reject(a) },
        ];
      case 'CONFIRMED':
        return [
          { label: 'Check in', icon: 'checkIn', run: () => this.checkIn(a) },
          { label: 'Cancel visit', icon: 'cancel', run: () => this.cancel(a) },
        ];
      case 'CHECKED_IN':
        return [
          {
            label: 'View repair',
            icon: 'view',
            run: () => this.router.navigate(['/staff/orders', a.repairOrderId]),
          },
        ];
      default:
        return [];
    }
  }

  protected confirm(a: Appointment) {
    this.forms.open(
      {
        title: `Confirm the visit of ${a.contactName}`,
        text: 'The client receives this time by email.',
        fields: [
          {
            key: 'scheduledAt',
            label: 'Date and time',
            type: 'datetime-local',
            value: toLocalInput(new Date(a.preferredAt)),
            hint: 'Filled in with the time the client asked for',
          },
        ],
        submit: 'Confirm visit',
        done: 'Visit confirmed.',
        save: (v) => this.api.confirm(a.id, new Date(v['scheduledAt']).toISOString()),
      },
      () => this.search.reload(),
    );
  }

  protected reject(a: Appointment) {
    this.forms.open(
      {
        title: 'Reject this request?',
        fields: [
          { key: 'reason', label: 'Message to the client', type: 'textarea', optional: true },
        ],
        submit: 'Reject request',
        done: 'Request rejected.',
        save: (v) => this.api.reject(a.id, v['reason'] ?? ''),
      },
      () => this.search.reload(),
    );
  }

  protected cancel(a: Appointment) {
    this.forms.open(
      {
        title: 'Cancel this visit?',
        text: `${a.contactName} gets an email. If the visit is soon, also call ${a.contactPhone}.`,
        submit: 'Cancel visit',
        done: 'Visit cancelled.',
        save: () => this.api.cancelVisit(a.id),
      },
      () => this.search.reload(),
    );
  }

  protected checkIn(a: Appointment) {
    this.actions.run(
      forkJoin({
        customers: this.api.customers(a.contactEmail),
        mechanics: this.api.mechanics(),
      }),
      '',
      ({ customers, mechanics }) => {
        // The company booked from its portal: there is nothing to choose.
        const fixed = a.source === 'BUSINESS';
        const known = fixed ? [] : customers.content.filter((c) => c.id !== a.company?.id);
        const choices = [
          ...(a.company && !fixed ? [{ value: a.company.id, label: a.company.name }] : []),
          ...known.map((c) => ({
            value: c.id,
            label: `${c.company?.name ?? c.fullName}, ${c.phone}`,
          })),
        ];
        const fields: Field[] = [
          { key: 'mileage', label: 'Mileage (km)', type: 'number', min: 0, optional: true },
          {
            key: 'mechanicId',
            label: 'Mechanic',
            type: 'select',
            optional: true,
            value: null,
            options: [
              { value: null, label: 'Assign later' },
              ...mechanics.map((m) => ({ value: m.id, label: m.fullName })),
            ],
          },
        ];
        if (choices.length) {
          fields.unshift({
            key: 'customerId',
            label: 'Customer record',
            type: 'select',
            optional: true,
            value: choices[0].value,
            hint: a.company
              ? `This car belongs to ${a.company.name}. Another choice takes it away from them`
              : 'Found with the same email address',
            options: [...choices, { value: null, label: 'Create a new customer' }],
          });
        }
        this.forms.open(
          {
            title: `Check in ${a.plateNumber}`,
            text: fixed ? `Booked by ${a.company?.name}.` : undefined,
            fields,
            submit: 'Check in',
            done: 'Repair order opened.',
            save: (v) =>
              this.api.checkIn(a.id, {
                customerId: v['customerId'] ?? null,
                mileage: v['mileage'],
                mechanicId: v['mechanicId'],
              }),
          },
          (order) => this.router.navigate(['/staff/orders', order.id]),
        );
      },
    );
  }

  protected walkIn() {
    this.actions.run(this.publicApi.services(), '', (services) => {
      const isDiagnosis = (v: FormValues) => v['type'] === 'DIAGNOSIS';
      this.forms.open(
        {
          title: 'Add a walk-in',
          fields: [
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
              options: services.map((s) => ({ value: s.id, label: s.name })),
            },
            { key: 'problem', label: 'Problem', type: 'textarea', showIf: isDiagnosis },
            { key: 'plateNumber', label: 'Number plate' },
            { key: 'make', label: 'Make' },
            { key: 'model', label: 'Model' },
            { key: 'contactName', label: 'Client name' },
            { key: 'contactPhone', label: 'Phone', type: 'tel' },
            { key: 'contactEmail', label: 'Email', type: 'email' },
          ],
          submit: 'Add walk-in',
          icon: 'add',
          done: 'Walk-in added. Check the car in when ready.',
          save: (v) =>
            this.api.createWalkIn({
              type: isDiagnosis(v) ? 'DIAGNOSIS' : 'FIXED_PRICE',
              serviceIds: v['serviceIds'] ?? [],
              problem: v['problem'] ?? '',
              plateNumber: v['plateNumber'],
              make: v['make'],
              model: v['model'],
              contactName: v['contactName'],
              contactPhone: v['contactPhone'],
              contactEmail: v['contactEmail'],
            }),
        },
        () => this.search.reload(),
      );
    });
  }
}
