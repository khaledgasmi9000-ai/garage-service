import { Component, inject } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';
import { PublicApi } from '../core/api';

@Component({
  imports: [RouterOutlet, RouterLink],
  template: `
    <header>
      <a class="name" routerLink="/">{{ shop().name }}</a>
      <a class="phone" [href]="'tel:' + shop().phone">{{ shop().phone }}</a>
    </header>
    <main><router-outlet /></main>
    <footer>
      <p>
        <strong>{{ shop().name }}</strong><br />{{ shop().address }}
      </p>
      <nav aria-label="Sign-in">
        <a routerLink="/business">Company sign-in</a>
        <a routerLink="/staff">Staff sign-in</a>
      </nav>
    </footer>
  `,
  styles: `
    header,
    nav {
      display: flex;
      flex-wrap: wrap;
      gap: 6px 24px;
    }
    footer {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: 6px 20px;
      padding: 14px max(16px, calc((100% - 1160px) / 2));
      background: var(--ink);
      color: #fff;
    }
    footer {
      padding-block: 28px;
    }
    a {
      color: #fff;
    }
    .name {
      font: 700 1.35rem/1.2 var(--head);
      text-decoration: none;
    }
    .phone {
      font-weight: 600;
      text-decoration: none;
    }
    main {
      min-height: 70vh;
    }
  `,
})
export class PublicLayout {
  protected readonly shop = inject(PublicApi).shop;
}
