import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import {
  KEYCLOAK_EVENT_SIGNAL,
  KeycloakEventType,
  includeBearerTokenInterceptor,
} from 'keycloak-angular';
import Keycloak from 'keycloak-js';
import { Auth, keycloakProviders, sessionInterceptor } from './auth';
import { config } from './config';

const settle = () => new Promise((resolve) => setTimeout(resolve));

describe('Staff sign-in', () => {
  function setup(authenticated: boolean, lastEvent = KeycloakEventType.Ready) {
    const keycloak = {
      authenticated,
      token: 'the-token',
      updateToken: async () => true,
      login: vi.fn(async () => {}),
    };
    TestBed.configureTestingModule({
      providers: [
        keycloakProviders[1],
        { provide: Keycloak, useValue: keycloak },
        { provide: KEYCLOAK_EVENT_SIGNAL, useValue: signal({ type: lastEvent }) },
        provideHttpClient(withInterceptors([sessionInterceptor, includeBearerTokenInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    return {
      keycloak,
      auth: TestBed.inject(Auth),
      http: TestBed.inject(HttpClient),
      server: TestBed.inject(HttpTestingController),
    };
  }

  it('adds the token to staff requests only', async () => {
    const { http, server } = setup(true);
    for (const path of ['/api/workshop/me', '/api/public/shop']) {
      http.get(config.gateway + path).subscribe();
    }
    http.get(`https://other.example${config.gateway}/api/workshop/me`).subscribe();
    await settle();
    const header = (url: string) => server.expectOne(url).request.headers.get('Authorization');
    expect(header(`${config.gateway}/api/workshop/me`)).toBe('Bearer the-token');
    expect(header(`${config.gateway}/api/public/shop`)).toBeNull();
    expect(header(`https://other.example${config.gateway}/api/workshop/me`)).toBeNull();
  });

  it('opens the sign-in page, then comes back to the same screen', async () => {
    const { auth, keycloak } = setup(false);
    expect(await auth.enter('/staff/parts')).toBe(false);
    expect(keycloak.login).toHaveBeenCalledWith({ redirectUri: `${location.origin}/staff/parts` });
  });

  it('does not turn in circles when the sign-in fails', async () => {
    const { auth, keycloak } = setup(false, KeycloakEventType.AuthError);
    expect(await auth.enter('/staff')).toBe(false);
    expect(keycloak.login).not.toHaveBeenCalled();
  });

  it('gives an admin the rights of a manager', async () => {
    const { auth, server } = setup(true);
    const entered = auth.enter('/staff');
    await settle();
    server
      .expectOne(`${config.gateway}/api/workshop/me`)
      .flush({ id: 'karim', fullName: 'Karim Haddad', email: '', role: 'ADMIN' });
    expect(await entered).toBe(true);
    expect(auth.isManager()).toBe(true);
    expect(auth.hasRole('MECHANIC')).toBe(false);
  });
});
