import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  imports: [RouterLink],
  template: `
    <section class="page stack">
      <h1>Check your inbox</h1>
      <p>
        We sent you an email with a private link. Use it to follow your car, see the quote and
        approve the work. Keep it to yourself: anyone with the link can answer for you.
      </p>
      <p>Next, the workshop confirms the time of your visit.</p>
      <p class="muted">
        Nothing received after a few minutes? Check the spam folder, then call us.
      </p>
      <div><a class="btn" routerLink="/">Back to the home page</a></div>
    </section>
  `,
  styles: `
    section {
      max-width: 680px;
      padding-top: 64px;
      font-size: 1.1rem;
    }
  `,
})
export class BookingSent {}
