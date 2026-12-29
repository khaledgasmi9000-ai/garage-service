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
import { CompanyUser, Role, StaffMember } from './models';

/** Addresses that need a token. */
const PRIVATE_API = ['workshop', 'inventory', 'billing', 'business'].map(
  (area) => `${config.gateway}/api/${area}/`,
);
const isPrivateApi = (url: string) => PRIVATE_API.some((address) => url.startsWith(address));
const escaped = (text: string) => text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

/**
 * Sign-in of the staff and of the companies, on the page of Keycloak. The tokens stay in memory: after a reload of the page,
 * Keycloak recognises its own session and sends the user straight back.
 */
@Injectable({ providedIn: 'root' })
export class Auth {
  private readonly keycloak = inject(Keycloak);
  private readonly events = inject(KEYCLOAK_EVENT_SIGNAL);
  private readonly http = inject(HttpClient);

  readonly user = signal<StaffMember | null>(null);
  /** Set instead of user for an employee of a client company. */
  readonly companyUser = signal<CompanyUser | null>(null);
  readonly isManager = computed(() => this.hasRole('MANAGER'));

  /** ADMIN includes MANAGER, as in the Keycloak realm. */
  hasRole(...roles: Role[]): boolean {
    const role = this.user()?.role;
    return !!role && (roles.includes(role) || (role === 'ADMIN' && roles.includes('MANAGER')));
  }

  /** Leaves for the sign-in page when needed. Returns false when the user cannot be identified. */
  async enter(path: string): Promise<boolean> {
    if (this.user() || this.companyUser()) return true;
    if (!this.keycloak.authenticated) {
      // The sign-in has just failed: going back at once could turn in circles.
      if (this.events().type === KeycloakEventType.AuthError) return false;
      await this.signIn(path);
      return false;
    }
    try {
      if (this.keycloak.hasRealmRole('BUSINESS')) {
        this.companyUser.set(
          await firstValueFrom(this.http.get<CompanyUser>(`${config.gateway}/api/business/me`)),
        );
        return true;
      }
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
    useValue: PRIVATE_API.map((address) =>
      createInterceptorCondition<IncludeBearerTokenCondition>({
        urlPattern: new RegExp(`^${escaped(address)}`),
      }),
    ),
  },
];

/** The session has ended: back to the sign-in page, then to the same screen. */
export const sessionInterceptor: HttpInterceptorFn = (request, next) => {
  if (!isPrivateApi(request.url)) return next(request);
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

/** Opens an area to its users, and sends the others to their own. */
const areaGuard =
  (area: 'staff' | 'business'): CanActivateFn =>
  async (_route, state) => {
    const router = inject(Router);
    const auth = inject(Auth);
    if (!(await auth.enter(state.url))) {
      return router.createUrlTree(['/sign-in-error'], { queryParams: { returnUrl: state.url } });
    }
    const own = auth.companyUser() ? 'business' : 'staff';
    return own === area || router.createUrlTree(['/' + own]);
  };
export const staffGuard = areaGuard('staff');
export const businessGuard = areaGuard('business');

/** Sends each role to its first screen. */
export const startGuard: CanActivateFn = () =>
  inject(Router).createUrlTree([inject(Auth).isManager() ? '/staff/dashboard' : '/staff/orders']);

/** Hides screens for comfort. The services enforce the real rules. */
export const roleGuard =
  (...roles: Role[]): CanActivateFn =>
  () =>
    inject(Auth).hasRole(...roles) || inject(Router).createUrlTree(['/staff']);
