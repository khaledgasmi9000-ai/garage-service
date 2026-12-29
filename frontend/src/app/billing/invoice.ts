import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { BillingApi, PublicApi } from '../core/api';
import { Auth } from '../core/auth';
import { Invoice } from '../core/models';
import { Actions, loader, saveFile } from '../core/ui';
import { Icon } from '../shared/icon';
import { LineTable, MoneyPipe, PriceTable } from '../shared/money';
import { Plate } from '../shared/plate';

@Component({
  imports: [DatePipe, Icon, RouterLink, LineTable, MoneyPipe, PriceTable, Plate],
  template: `
    <div class="page">
      @if (data.value(); as i) {
        <div class="page-head no-print">
          @if (i.repairOrderId) {
            <a [routerLink]="[repairs, i.repairOrderId]">Back to {{ i.orderNumber }}</a>
          } @else {
            <a [routerLink]="invoices">Back to the invoices</a>
          }
          <div class="row">
            <button class="btn" type="button" (click)="print()">
              <app-icon name="print" />Print
            </button>
            <button
              class="btn main"
              type="button"
              [disabled]="actions.busy()"
              (click)="download(i)"
            >
              <app-icon name="download" />Download PDF
            </button>
          </div>
        </div>
        <article class="panel stack">
          <header>
            <div>
              <h2>{{ shop().name }}</h2>
              <p>{{ shop().address }}<br />{{ shop().phone }}</p>
            </div>
            <div class="right">
              <h1>Invoice</h1>
              <p>{{ i.number }}<br />{{ i.issuedAt | date: 'd MMMM y' }}</p>
            </div>
          </header>
          <div class="two">
            <p>
              <strong>{{ i.customerName }}</strong><br />
              @if (i.taxNumber) {
                {{ i.address }}<br />Tax number: {{ i.taxNumber }}<br />
              }
              {{ i.customerPhone }}<br />{{ i.customerEmail }}
            </p>
            @if (i.month) {
              <p>
                <strong>{{ i.month + '-01' | date: 'MMMM y' }}</strong><br />Repairs:
                {{ i.repairs }}
              </p>
            } @else {
              @let r = i.details[0];
              <p>
                <app-plate [number]="r.plateNumber" /><br />{{ r.vehicle }}<br />{{ r.orderNumber }}
              </p>
            }
          </div>
          @if (i.month) {
            @for (r of i.details; track r.repairOrderId) {
              <section>
                <h3>
                  <span>
                    <app-plate [number]="r.plateNumber" /> {{ r.vehicle }}, {{ r.orderNumber }},
                    {{ r.completedAt | date: 'd MMMM' }}
                  </span>
                  <span class="num">{{ r.subtotal | money }}</span>
                </h3>
                <app-line-table [lines]="r.lines" />
              </section>
            }
            <app-price-table
              [quote]="{
                subtotal: i.subtotal,
                taxRate: i.taxRate,
                taxAmount: i.taxAmount,
                total: i.total,
              }"
            />
          } @else {
            <app-price-table
              [quote]="{
                subtotal: i.subtotal,
                taxRate: i.taxRate,
                taxAmount: i.taxAmount,
                total: i.total,
                lines: i.details[0].lines,
              }"
            />
          }
        </article>
      } @else {
        <p>{{ data.error() || 'Loading the invoice…' }}</p>
      }
    </div>
  `,
  styles: `
    .page {
      max-width: 880px;
    }
    article {
      gap: 36px;
      padding: clamp(20px, 5vw, 52px);
    }
    header {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      gap: 20px;
    }
    h3 {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      gap: 8px 20px;
      align-items: center;
      margin: 0 12px 8px 0;
    }
    section {
      break-inside: avoid;
    }
    .right {
      text-align: right;
    }
  `,
})
export class InvoicePage implements OnInit {
  readonly id = input.required<string>();
  private readonly api = inject(BillingApi);
  protected readonly actions = inject(Actions);
  private readonly area = inject(Auth).companyUser() ? '/business' : '/staff';
  protected readonly repairs = this.area === '/staff' ? '/staff/orders' : '/business/repairs';
  protected readonly invoices = `${this.area}/invoices`;
  protected readonly shop = inject(PublicApi).shop;
  protected readonly data = loader(() => this.api.invoice(Number(this.id())));

  ngOnInit() {
    this.data.reload();
  }

  protected download(invoice: Invoice) {
    this.actions.run(this.api.invoicePdf(invoice.id), '', (file) =>
      saveFile(file, `${invoice.number}.pdf`),
    );
  }

  protected print() {
    window.print();
  }
}
