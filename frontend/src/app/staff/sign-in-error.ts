import { Component, inject, input } from '@angular/core';
import { Auth } from '../core/auth';

/** The user is unknown, has no role, or the server does not answer. */
@Component({
  template: `
    <main class="panel stack">
      <h1>We could not sign you in</h1>
      <p>
        The server may be starting, or your account may not have a role or a company yet. Try again
        in a moment, or ask your administrator.
      </p>
      <div class="actions">
        <button class="btn main" type="button" (click)="retry()">Try again</button>
        <button class="btn" type="button" (click)="auth.logout()">Use another account</button>
      </div>
    </main>
  `,
  styles: `
    main {
      max-width: 520px;
      margin: 15vh auto 0;
      padding: 32px;
    }
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: 12px;
    }
  `,
})
export class SignInError {
  readonly returnUrl = input<string>();
  protected readonly auth = inject(Auth);

  protected retry() {
    const target = this.returnUrl();
    // Only addresses of the two private areas are followed. The page is loaded again from the start.
    location.assign(target && /^\/(staff|business)(\/|\?|$)/.test(target) ? target : '/staff');
  }
}
