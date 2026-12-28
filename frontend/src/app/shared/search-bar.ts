import { Component, input } from '@angular/core';
import { TableSearch } from '../core/ui';
import { Icon } from './icon';

/** Filters of a table and their button. See tableSearch for the two stages. */
@Component({
  selector: 'app-search-bar',
  imports: [Icon],
  template: `
    @let s = search();
    <form role="search" (submit)="$event.preventDefault(); s.next()">
      <div class="stack"><ng-content /></div>
      <button class="btn" type="submit" [class.main]="s.editing()">
        <app-icon [name]="s.editing() ? 'search' : 'newSearch'" />
        {{ s.editing() ? 'Search' : 'New Search' }}
      </button>
    </form>
    @if (s.error()) {
      <p class="error" role="alert">{{ s.error() }}</p>
    }
    <p class="muted" aria-live="polite">
      {{ s.editing() ? 'Set the filters, then press Search.' : '' }}
    </p>
  `,
  styles: `
    :host {
      display: grid;
      gap: 10px;
    }
    form {
      display: grid;
      grid-template-columns: minmax(0, 1fr) auto;
      align-items: start;
      gap: 12px;
    }
    button {
      min-width: 160px;
      min-height: 52px;
    }
    p:empty {
      display: none;
    }
    @media (max-width: 620px) {
      form {
        grid-template-columns: minmax(0, 1fr);
      }
    }
  `,
})
export class SearchBar {
  readonly search = input.required<TableSearch>();
}
