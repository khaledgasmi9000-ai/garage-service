import { DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DemoApi } from '../core/api';
import { loader } from '../core/ui';

/** Stands in for Mailpit while the backend does not exist. */
@Component({
  imports: [DatePipe, RouterLink],
  template: `
    <section class="page stack">
      <h1>Demo inbox</h1>
      <p class="muted">
        Every email the platform would send, newest first. No real email leaves this page.
      </p>
      @for (mail of emails.value(); track mail.id) {
        <article class="panel">
          <p class="muted">To {{ mail.to }}, {{ mail.sentAt | date: 'd MMM, HH:mm' }}</p>
          <h2>{{ mail.subject }}</h2>
          <p>{{ mail.body }}</p>
          @if (mail.link; as link) {
            <a [routerLink]="link">{{
              link.startsWith('/track') ? 'Follow my car' : 'Open the repair'
            }}</a>
          }
        </article>
      }
    </section>
  `,
  styles: `
    section {
      max-width: 760px;
    }
    article {
      display: grid;
      gap: 6px;
    }
    a {
      font-weight: 600;
    }
  `,
})
export class DemoInbox {
  private readonly api = inject(DemoApi);
  protected readonly emails = loader(() => this.api.emails());

  constructor() {
    this.emails.reload();
  }
}
