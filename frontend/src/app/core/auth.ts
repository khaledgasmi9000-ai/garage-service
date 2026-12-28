import { HttpInterceptorFn } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { DEMO_PASSWORD, STAFF } from '../mock/mock-seed';
import { Role, StaffMember } from './models';

const SESSION_KEY = 'garage-demo-user';

/**
 * Demo login, checked in the browser: it protects nothing. Keycloak will replace the inside of this class.
 * The rest of the application only uses its public members.
 */
@Injectable({ providedIn: 'root' })
export class Auth {
  readonly user = signal<StaffMember | null>(
    STAFF.find((s) => s.id === sessionStorage.getItem(SESSION_KEY)) ?? null,
  );
  readonly isManager = computed(() => this.hasRole('MANAGER'));
  readonly token = computed(() => (this.user() ? `demo-${this.user()?.id}` : null));

  /** ADMIN includes MANAGER, as in the Keycloak realm. */
  hasRole(...roles: Role[]): boolean {
    const role = this.user()?.role;
    return !!role && (roles.includes(role) || (role === 'ADMIN' && roles.includes('MANAGER')));
  }

  login(username: string, password: string): boolean {
    const user = STAFF.find((s) => s.id === username.trim().toLowerCase());
    if (!user || password !== DEMO_PASSWORD) return false;
    sessionStorage.setItem(SESSION_KEY, user.id);
    this.user.set(user);
    return true;
  }

  logout(): void {
    sessionStorage.removeItem(SESSION_KEY);
    this.user.set(null);
  }
}

/** Adds the token to staff requests only, never to the public area. */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const token = inject(Auth).token();
  const needsToken = /\/api\/(workshop|inventory)\//.test(request.url);
  return next(
    token && needsToken
      ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
      : request,
  );
};

export const staffGuard: CanActivateFn = (_route, state) =>
  inject(Auth).user()
    ? true
    : inject(Router).createUrlTree(['/staff/login'], { queryParams: { returnUrl: state.url } });

/** Hides screens for comfort. The services enforce the real rules. */
export const roleGuard =
  (...roles: Role[]): CanActivateFn =>
  () =>
    inject(Auth).hasRole(...roles) || inject(Router).createUrlTree(['/staff']);
