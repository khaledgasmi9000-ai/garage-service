import { HttpClient, HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import {
  INCLUDE_BEARER_TOKEN_INTERCEPTOR_CONFIG,
  IncludeBearerTokenCondition,
  KEYCLOAK_EVENT_SIGNAL,
  KeycloakEventType,
  createInterceptorCondition,
  provideKeycloak,
} from 'keycloak-angular';
import Keycloak from 'keycloak-js';
import { catchError, firstValueFrom, throwError } from 'rxjs';
import { config } from './config';
import { Role, StaffMember } from './models';

const STAFF_API = [`${config.gateway}/api/workshop/`, `${config.gateway}/api/inventory/`];
const isStaffApi = (url: string) => STAFF_API.some((address) => url.startsWith(address));
const escaped = (text: string) => text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

/**
 * Staff sign-in, on the page of Keycloak. The tokens stay in memory: after a reload of the page,
 * Keycloak recognises its own session and sends the user straight back.
 */
@Injectable({ providedIn: 'root' })
export class Auth {
  private readonly keycloak = inject(Keycloak);
  private readonly events = inject(KEYCLOAK_EVENT_SIGNAL);
  private readonly http = inject(HttpClient);

  readonly user = signal<StaffMember | null>(null);
  readonly isManager = computed(() => this.hasRole('MANAGER'));

  /** ADMIN includes MANAGER, as in the Keycloak realm. */
  hasRole(...roles: Role[]): boolean {
    const role = this.user()?.role;
    return !!role && (roles.includes(role) || (role === 'ADMIN' && roles.includes('MANAGER')));
  }

  /** Leaves for the sign-in page when needed. Returns false when the user cannot be identified. */
  async enter(path: string): Promise<boolean> {
    if (this.user()) return true;
    if (!this.keycloak.authenticated) {
      // The sign-in has just failed: going back at once could turn in circles.
      if (this.events().type === KeycloakEventType.AuthError) return false;
      await this.signIn(path);
      return false;
    }
    try {
      // This call also makes the user known to Workshop: a mechanic can then receive repairs.
      this.user.set(
        await firstValueFrom(this.http.get<StaffMember>(`${config.gateway}/api/workshop/me`)),
      );
      return true;
    } catch {
      return false;
    }
  }

  signIn(path: string): Promise<void> {
    return this.keycloak.login({ redirectUri: location.origin + path });
  }

  logout(): void {
    this.keycloak.logout({ redirectUri: `${location.origin}/staff` });
  }
}

export const keycloakProviders = [
  provideKeycloak({
    config: { url: config.keycloak, realm: 'garage', clientId: 'garage-web' },
    // No "onLoad": clients on the public pages never meet Keycloak.
    initOptions: { pkceMethod: 'S256', checkLoginIframe: false },
  }),
  {
    // The token is renewed when needed, and never sent to the public area or to another site.
    provide: INCLUDE_BEARER_TOKEN_INTERCEPTOR_CONFIG,
    useValue: STAFF_API.map((address) =>
      createInterceptorCondition<IncludeBearerTokenCondition>({
        urlPattern: new RegExp(`^${escaped(address)}`),
      }),
    ),
  },
];

/** The session has ended: back to the sign-in page, then to the same screen. */
export const sessionInterceptor: HttpInterceptorFn = (request, next) => {
  if (!isStaffApi(request.url)) return next(request);
  const keycloak = inject(Keycloak);
  return next(request).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401 && !keycloak.authenticated) {
        keycloak.login({ redirectUri: location.href });
      }
      return throwError(() => error);
    }),
  );
};

export const staffGuard: CanActivateFn = async (_route, state) => {
  const router = inject(Router);
  return (
    (await inject(Auth).enter(state.url)) ||
    router.createUrlTree(['/sign-in-error'], { queryParams: { returnUrl: state.url } })
  );
};

/** Sends each role to its first screen. */
export const startGuard: CanActivateFn = () =>
  inject(Router).createUrlTree([
    inject(Auth).isManager() ? '/staff/appointments' : '/staff/orders',
  ]);

/** Hides screens for comfort. The services enforce the real rules. */
export const roleGuard =
  (...roles: Role[]): CanActivateFn =>
  () =>
    inject(Auth).hasRole(...roles) || inject(Router).createUrlTree(['/staff']);
