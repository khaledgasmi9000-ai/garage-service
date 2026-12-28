import { Component, input } from '@angular/core';
import { MatMenuModule } from '@angular/material/menu';
import { Icon, IconName } from './icon';

export interface RowAction {
  label: string;
  icon: IconName;
  run: () => void;
}

/**
 * Last column of every table whose rows have actions:
 * one action is a button with its icon, several are a gear that opens a menu.
 */
@Component({
  selector: 'app-row-actions',
  imports: [MatMenuModule, Icon],
  template: `
    @let all = actions();
    @if (all.length === 1) {
      <button
        type="button"
        [title]="all[0].label"
        [attr.aria-label]="all[0].label + ': ' + of()"
        (click)="all[0].run()"
      >
        <app-icon [name]="all[0].icon" />
      </button>
    } @else if (all.length) {
      <button
        type="button"
        title="Actions"
        [attr.aria-label]="'Actions: ' + of()"
        [matMenuTriggerFor]="menu"
      >
        <app-icon name="gear" />
      </button>
    }
    <mat-menu #menu xPosition="before">
      @for (a of all; track a.label) {
        <button mat-menu-item type="button" (click)="a.run()">
          <span class="item"><app-icon [name]="a.icon" />{{ a.label }}</span>
        </button>
      }
    </mat-menu>
  `,
  styles: `
    /* Above the link that covers the row. */
    :host {
      position: relative;
      z-index: 1;
      display: inline-block;
    }
    button:not([mat-menu-item]) {
      display: grid;
      place-items: center;
      width: 44px;
      height: 44px;
      border: 2px solid transparent;
      border-radius: 6px;
      background: transparent;
      color: var(--ink);
      cursor: pointer;
    }
    button:not([mat-menu-item]):hover,
    button[aria-expanded='true'] {
      border-color: var(--ink);
      background: var(--paper);
    }
    .item {
      display: flex;
      align-items: center;
      gap: 12px;
    }
  `,
})
export class RowActions {
  readonly actions = input.required<RowAction[]>();
  /** What the row is about, for screen readers. */
  readonly of = input.required<string>();
}
