import { Component, computed, input } from '@angular/core';
import { PAGE_SIZE } from '../core/api';
import { TableSearch } from '../core/ui';
import { Icon } from './icon';

/** Number of rows and page buttons, under every table that can grow. */
@Component({
  selector: 'app-pager',
  imports: [Icon],
  template: `
    @let s = search();
    @if (s.total()) {
      <nav aria-label="Pages">
        <span class="muted" aria-live="polite"
          >{{ first() }} to {{ last() }} of {{ s.total() }}</span
        >
        @if (pages() > 1) {
          <button
            class="btn"
            type="button"
            [disabled]="s.page() === 0"
            (click)="s.goTo(s.page() - 1)"
          >
            <app-icon name="previous" />Previous
          </button>
          <span>Page {{ s.page() + 1 }} of {{ pages() }}</span>
          <button
            class="btn"
            type="button"
            [disabled]="s.page() >= pages() - 1"
            (click)="s.goTo(s.page() + 1)"
          >
            Next<app-icon name="following" />
          </button>
        }
      </nav>
    }
  `,
  styles: `
    nav {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 10px 16px;
    }
    .muted {
      margin-right: auto;
    }
    @media (max-width: 480px) {
      nav {
        gap: 10px 8px;
      }
      .btn {
        padding: 0 12px;
      }
      .muted {
        flex-basis: 100%;
      }
    }
  `,
})
export class Pager {
  readonly search = input.required<TableSearch>();
  protected readonly pages = computed(() => Math.ceil(this.search().total() / PAGE_SIZE));
  protected readonly first = computed(() => this.search().page() * PAGE_SIZE + 1);
  protected readonly last = computed(() =>
    Math.min(this.search().total(), (this.search().page() + 1) * PAGE_SIZE),
  );
}
