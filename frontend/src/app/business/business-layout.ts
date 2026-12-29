import { Component, computed, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { Auth } from '../core/auth';
import { AreaHeader, AreaLink } from '../shared/area-header';

const LINKS: AreaLink[] = [
  { path: '/business', label: 'Overview' },
  { path: '/business/repairs', label: 'Repairs' },
  { path: '/business/invoices', label: 'Invoices' },
];

/** The company is always shown: a wrong number in Keycloak is then noticed at once. */
@Component({
  imports: [RouterOutlet, AreaHeader],
  template: `
    <app-area-header home="/business" label="Company area" [links]="links" [user]="user()" />
    <main><router-outlet /></main>
  `,
})
export class BusinessLayout {
  private readonly auth = inject(Auth);
  protected readonly links = LINKS;
  protected readonly user = computed(() => {
    const user = this.auth.companyUser();
    return user ? `${user.fullName}, ${user.companyName}` : '';
  });
}
