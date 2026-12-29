import { Component, computed, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { Auth } from '../core/auth';
import { Role } from '../core/models';
import { AreaHeader, AreaLink } from '../shared/area-header';

const LINKS: (AreaLink & { roles?: Role[] })[] = [
  { path: '/staff/dashboard', label: 'Dashboard', roles: ['MANAGER'] },
  { path: '/staff/appointments', label: 'Appointments', roles: ['MANAGER'] },
  { path: '/staff/orders', label: 'Repairs' },
  { path: '/staff/parts', label: 'Parts' },
  { path: '/staff/services', label: 'Services', roles: ['MANAGER'] },
  { path: '/staff/customers', label: 'Customers', roles: ['MANAGER'] },
  { path: '/staff/invoices', label: 'Invoices', roles: ['MANAGER'] },
  { path: '/staff/settings', label: 'Settings', roles: ['ADMIN'] },
];

@Component({
  imports: [RouterOutlet, AreaHeader],
  template: `
    <app-area-header
      home="/staff"
      label="Staff area"
      [links]="links()"
      [user]="auth.user()?.fullName ?? ''"
    />
    <main><router-outlet /></main>
  `,
})
export class StaffLayout {
  protected readonly auth = inject(Auth);
  protected readonly links = computed(() =>
    LINKS.filter((l) => !l.roles || this.auth.hasRole(...l.roles)),
  );
}
