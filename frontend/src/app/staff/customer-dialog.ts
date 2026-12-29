import { DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { RouterLink } from '@angular/router';
import { CustomerDetail } from '../core/models';
import { Plate } from '../shared/plate';
import { Status } from '../shared/status';

@Component({
  imports: [DatePipe, RouterLink, MatDialogModule, Plate, Status],
  template: `
    <h2 mat-dialog-title>{{ c.company?.name ?? c.fullName }}</h2>
    <mat-dialog-content class="stack">
      <dl class="facts">
        @if (c.company) {
          <dt>Company number</dt>
          <dd>
            <strong>{{ c.id }}</strong>
            <span class="muted">&ngsp;for its accounts in Keycloak</span>
          </dd>
          <dt>Tax number</dt>
          <dd>{{ c.company.taxNumber }}</dd>
          <dt>Address</dt>
          <dd>{{ c.company.address }}</dd>
          <dt>Contact</dt>
          <dd>{{ c.fullName }}</dd>
        }
        <dt>Phone</dt>
        <dd>
          <a [href]="'tel:' + c.phone">{{ c.phone }}</a>
        </dd>
        <dt>Email</dt>
        <dd>{{ c.email }}</dd>
      </dl>
      <h3>Cars</h3>
      @for (v of c.vehicles; track v.id) {
        <div class="row">
          <app-plate [number]="v.plateNumber" /> {{ v.make }} {{ v.model }}
          @if (v.mileage) {
            <span class="muted">{{ v.mileage.toLocaleString('en') }} km</span>
          }
        </div>
      }
      <h3>Repairs</h3>
      @for (o of c.orders; track o.id) {
        <div class="repair">
          <a [routerLink]="['/staff/orders', o.id]" mat-dialog-close>{{ o.title }}</a>
          <app-status [value]="o.status" />
          <span class="muted">{{ o.number }}, {{ o.updatedAt | date: 'd MMM y' }}</span>
        </div>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button type="button" class="btn" mat-dialog-close>Close</button>
    </mat-dialog-actions>
  `,
  styles: `
    mat-dialog-content {
      color: var(--ink);
    }
    .repair {
      display: grid;
      grid-template-columns: minmax(0, 1fr) auto;
      gap: 2px 12px;
      padding-bottom: 10px;
      border-bottom: 1px solid var(--line);
    }
    mat-dialog-actions {
      padding: 12px 24px 20px;
    }
  `,
})
export class CustomerDialog {
  protected readonly c = inject<CustomerDetail>(MAT_DIALOG_DATA);
}
