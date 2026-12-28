import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { PublicApi, WorkshopApi } from '../core/api';
import { Invoice } from '../core/models';
import { Actions, loader, saveFile } from '../core/ui';
import { Icon } from '../shared/icon';
import { PriceTable } from '../shared/money';
import { Plate } from '../shared/plate';

@Component({
  imports: [DatePipe, Icon, RouterLink, PriceTable, Plate],
  template: `
    <div class="page">
      @if (data.value(); as i) {
        <div class="page-head no-print">
          <a [routerLink]="['/staff/orders', i.repairOrderId]">Back to {{ i.orderNumber }}</a>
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
              <strong>{{ i.customerName }}</strong><br />{{ i.customerPhone }}<br />{{
                i.customerEmail
              }}
            </p>
            <p>
              <app-plate [number]="i.plateNumber" /><br />{{ i.vehicle }}<br />{{ i.orderNumber }}
            </p>
          </div>
          <app-price-table [quote]="i" />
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
    .right {
      text-align: right;
    }
  `,
})
export class InvoicePage implements OnInit {
  readonly id = input.required<string>();
  private readonly api = inject(WorkshopApi);
  protected readonly actions = inject(Actions);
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
