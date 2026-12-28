import { Component, inject } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';
import { DemoApi } from './core/api';
import { Actions } from './core/ui';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink],
  template: `
    <router-outlet />
    <!-- Remove this bar together with the simulated API. -->
    <aside class="no-print" aria-label="Demo tools">
      <span>Demo data</span>
      <a routerLink="/">Client site</a>
      <a routerLink="/staff">Staff area</a>
      <a routerLink="/demo/inbox">Inbox</a>
      <button type="button" (click)="reset()">Reset</button>
    </aside>
  `,
  styles: `
    :host {
      display: block;
      padding-bottom: 44px;
    }
    aside {
      position: fixed;
      z-index: 5;
      inset: auto 0 0;
      display: flex;
      align-items: center;
      justify-content: center;
      gap: clamp(10px, 3vw, 24px);
      height: 44px;
      padding: 0 12px;
      background: #ffe08a;
      font-size: 0.9375rem;
      white-space: nowrap;
    }
    span {
      font-weight: 600;
    }
    a,
    button {
      padding: 10px 0;
      border: 0;
      background: none;
      color: var(--ink);
      font: inherit;
      text-decoration: underline;
      cursor: pointer;
    }
    @media (max-width: 420px) {
      span {
        display: none;
      }
    }
  `,
})
export class App {
  private readonly demo = inject(DemoApi);
  private readonly actions = inject(Actions);

  protected reset() {
    if (!confirm('Erase your changes and restore the original demo data?')) return;
    this.actions.run(this.demo.reset(), '', () => location.assign('/'));
  }
}
