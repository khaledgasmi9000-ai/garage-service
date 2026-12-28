import { Component, computed, input } from '@angular/core';

/** A number plate. "142 TU 3856" is drawn like a Tunisian plate, anything else as written. */
@Component({
  selector: 'app-plate',
  template: `
    <span class="plate" [attr.aria-label]="number()">
      @if (parts(); as p) {
        <!-- Separate boxes keep the numbers on both sides of the Arabic word. -->
        <span class="tn" dir="ltr" aria-hidden="true">
          <b>{{ p[0] }}</b><i lang="ar">تونس</i><b>{{ p[1] }}</b>
        </span>
      } @else {
        {{ number() }}
      }
    </span>
  `,
  styles: `
    .plate {
      display: inline-block;
      padding: 0.16em 0.6em 0.2em;
      border-radius: 0.22em;
      background: #101112;
      box-shadow:
        inset 0 0 0 0.09em #101112,
        inset 0 0 0 0.15em #e9e9e4;
      color: #fff;
      font: 700 1.05em/1.35 var(--head);
      letter-spacing: 0.05em;
      font-variant-numeric: tabular-nums;
      white-space: nowrap;
    }
    .tn {
      display: inline-flex;
      align-items: baseline;
      gap: 0.45em;
    }
    b {
      font-weight: inherit;
    }
    i {
      font-style: normal;
      font-size: 0.85em;
      letter-spacing: 0;
    }
  `,
})
export class Plate {
  readonly number = input.required<string>();
  protected readonly parts = computed(() => {
    const match = /^(\d{1,3})\s*TU\s*(\d{1,4})$/i.exec(this.number().trim());
    return match ? [match[1], match[2]] : null;
  });
}
