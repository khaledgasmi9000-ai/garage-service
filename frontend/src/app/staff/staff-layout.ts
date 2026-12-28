import { Component, computed, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { PublicApi } from '../core/api';
import { Auth } from '../core/auth';
import { Role } from '../core/models';

const LINKS: { path: string; label: string; roles?: Role[] }[] = [
  { path: 'appointments', label: 'Appointments', roles: ['MANAGER'] },
  { path: 'orders', label: 'Repairs' },
  { path: 'parts', label: 'Parts' },
  { path: 'services', label: 'Services', roles: ['MANAGER'] },
  { path: 'customers', label: 'Customers', roles: ['MANAGER'] },
  { path: 'invoices', label: 'Invoices', roles: ['MANAGER'] },
  { path: 'settings', label: 'Settings', roles: ['ADMIN'] },
];

@Component({
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <header class="no-print">
      <a class="name" routerLink="/staff">{{ shop().name }}</a>
      <nav aria-label="Staff area">
        @for (link of links(); track link.path) {
          <a [routerLink]="link.path" routerLinkActive="on" ariaCurrentWhenActive="page">{{
            link.label
          }}</a>
        }
      </nav>
      <div class="user">
        <span>{{ auth.user()?.fullName }}</span>
        <button type="button" (click)="leave()">Sign out</button>
      </div>
    </header>
    <main><router-outlet /></main>
  `,
  styles: `
    header {
      display: grid;
      grid-template-columns: auto minmax(0, 1fr) auto;
      align-items: center;
      gap: 0 28px;
      padding: 0 clamp(16px, 4vw, 40px);
      background: var(--ink);
      color: #fff;
    }
    a,
    button {
      color: #fff;
      text-decoration: none;
    }
    .name {
      padding: 14px 0;
      font: 700 1.25rem/1.2 var(--head);
    }
    nav {
      display: flex;
      overflow-x: auto;
      scrollbar-width: none;
    }
    nav a {
      flex: none;
      padding: 17px 13px 13px;
      border-bottom: 4px solid transparent;
      color: #d3d5d6;
      font-weight: 500;
    }
    nav a:hover {
      color: #fff;
    }
    nav .on {
      border-color: var(--red);
      color: #fff;
    }
    .user {
      display: flex;
      align-items: center;
      gap: 14px;
      white-space: nowrap;
    }
    button {
      min-height: 44px;
      padding: 0;
      border: 0;
      background: none;
      font: inherit;
      text-decoration: underline;
      cursor: pointer;
    }
    @media (max-width: 1000px) {
      header {
        grid-template-columns: 1fr auto;
      }
      nav {
        grid-row: 2;
        grid-column: 1 / -1;
        margin: 0 -13px;
      }
      nav a {
        padding-top: 8px;
      }
    }
    @media (max-width: 480px) {
      .user span {
        display: none;
      }
    }
  `,
})
export class StaffLayout {
  protected readonly auth = inject(Auth);
  protected readonly shop = inject(PublicApi).shop;
  private readonly router = inject(Router);
  protected readonly links = computed(() =>
    LINKS.filter((l) => !l.roles || this.auth.hasRole(...l.roles)),
  );

  protected leave() {
    this.auth.logout();
    this.router.navigateByUrl('/staff/login');
  }
}
