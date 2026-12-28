import { Component, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatInputModule } from '@angular/material/input';
import { Router, RouterLink } from '@angular/router';
import { PublicApi } from '../core/api';
import { Auth } from '../core/auth';
import { DEMO_PASSWORD } from '../mock/mock-seed';

/** Model for the Keycloak login page, which will replace this screen. */
@Component({
  imports: [ReactiveFormsModule, MatInputModule, RouterLink],
  template: `
    <main>
      <a class="name" routerLink="/">{{ shop().name }}</a>
      <form class="panel stack" [formGroup]="form" (ngSubmit)="enter()">
        <h1>Staff sign-in</h1>
        <mat-form-field>
          <mat-label>Username</mat-label>
          <input
            matInput
            formControlName="username"
            autocomplete="username"
            autocapitalize="none"
            spellcheck="false"
          />
          <mat-error>Enter your username</mat-error>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Password</mat-label>
          <input
            matInput
            type="password"
            formControlName="password"
            autocomplete="current-password"
          />
          <mat-error>Enter your password</mat-error>
        </mat-form-field>
        @if (failed()) {
          <p class="error" role="alert">The username or password is not correct.</p>
        }
        <button class="btn main" type="submit">Sign in</button>
      </form>
      <p class="hint">
        Demo accounts: <b>sami</b> or <b>nour</b> (mechanics), <b>leila</b> (manager),
        <b>karim</b> (admin). Password: <b>{{ password }}</b>
      </p>
    </main>
  `,
  styles: `
    :host {
      display: grid;
      place-items: center;
      min-height: calc(100vh - 44px);
      padding: 32px 16px;
      background: linear-gradient(to bottom, var(--red) 0 45%, transparent 45%);
    }
    main {
      display: grid;
      gap: 18px;
      width: 100%;
      max-width: 420px;
    }
    .name {
      color: #fff;
      font: 700 1.5rem/1.2 var(--head);
      text-align: center;
      text-decoration: none;
    }
    .panel {
      padding: 32px;
      box-shadow: 0 6px 24px #0000002e;
    }
    .hint {
      color: var(--muted);
      font-size: 0.9375rem;
      text-align: center;
    }
    b {
      font-weight: 600;
    }
  `,
})
export class Login {
  readonly returnUrl = input<string>();
  protected readonly shop = inject(PublicApi).shop;
  protected readonly password = DEMO_PASSWORD;
  protected readonly failed = signal(false);
  private readonly auth = inject(Auth);
  private readonly router = inject(Router);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    username: ['', Validators.required],
    password: ['', Validators.required],
  });

  protected enter() {
    if (this.form.invalid) return;
    const { username, password } = this.form.getRawValue();
    if (!this.auth.login(username, password)) {
      this.failed.set(true);
      this.form.controls.password.reset();
      return;
    }
    const target = this.returnUrl();
    // Only addresses of the staff area are followed.
    this.router.navigateByUrl(target?.startsWith('/staff/') ? target : '/staff');
  }
}
