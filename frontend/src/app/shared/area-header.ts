import { Component, inject, input } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { PublicApi } from '../core/api';
import { Auth } from '../core/auth';

export interface AreaLink {
  path: string;
  label: string;
}

/** Name of the shop, menu and user, at the top of the private areas. */
@Component({
  selector: 'app-area-header',
  imports: [RouterLink, RouterLinkActive],
  template: `
    <header class="no-print">
      <a class="name" [routerLink]="home()">{{ shop().name }}</a>
      <nav [attr.aria-label]="label()">
        @for (link of links(); track link.path) {
          <a
            [routerLink]="link.path"
            routerLinkActive="on"
            [routerLinkActiveOptions]="{ exact: link.path === home() }"
            ariaCurrentWhenActive="page"
            >{{ link.label }}</a
          >
        }
      </nav>
      <div class="user">
        <span>{{ user() }}</span>
        <button type="button" (click)="auth.logout()">Sign out</button>
      </div>
    </header>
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
    @media (max-width: 1100px) {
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
export class AreaHeader {
  readonly home = input.required<string>();
  readonly label = input.required<string>();
  /** With their full address. */
  readonly links = input.required<AreaLink[]>();
  readonly user = input.required<string>();
  protected readonly auth = inject(Auth);
  protected readonly shop = inject(PublicApi).shop;
}
