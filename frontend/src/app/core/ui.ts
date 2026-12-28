import { HttpErrorResponse } from '@angular/common/http';
import { DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Observable, Subscription, of, switchMap } from 'rxjs';
import { PAGE_SIZE } from './api';
import { Page } from './models';

export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.error?.detail) return error.error.detail;
    if (error.status === 0 || error.status === 503) {
      return 'The server cannot be reached. Try again in a moment.';
    }
  }
  return 'Something went wrong. Try again.';
}

/** Runs an action and tells the user how it ended. */
@Injectable({ providedIn: 'root' })
export class Actions {
  private readonly snackBar = inject(MatSnackBar);
  readonly busy = signal(false);

  run<T>(request: Observable<T>, message: string, then?: (result: T) => void, failed?: () => void) {
    if (this.busy()) return;
    this.busy.set(true);
    request.subscribe({
      next: (result) => {
        this.busy.set(false);
        if (message) this.say(message);
        then?.(result);
      },
      error: (error) => {
        this.busy.set(false);
        this.say(errorMessage(error));
        failed?.();
      },
    });
  }

  say(message: string) {
    this.snackBar.open(message, 'Close', { duration: 5000 });
  }
}

/** Data of a screen, with its loading error. Must be created while a component is built. */
export function loader<T>(source: () => Observable<T>) {
  const value = signal<T | null>(null);
  const error = signal('');
  let running: Subscription | undefined;
  inject(DestroyRef).onDestroy(() => running?.unsubscribe());

  const reload = () => {
    running?.unsubscribe();
    running = source().subscribe({
      next: (result) => {
        value.set(result);
        error.set('');
      },
      error: (e) => error.set(errorMessage(e)),
    });
  };
  return { value, error, reload };
}

/**
 * Search of a table, in two stages.
 * Stage 1: the filters are locked and describe the rows shown.
 * Stage 2 ("editing"): the filters are back to their defaults and open, and the table is empty.
 */
export function tableSearch<F extends object, T>(
  defaults: () => F,
  source: (filters: F, page: number) => Observable<Page<T>>,
  /** Filters of the first search, when a link of another page chose them. */
  first: Partial<F> = {},
) {
  const filters = signal({ ...defaults(), ...first });
  const editing = signal(false);
  const page = signal(0);
  const data = loader(() =>
    source(filters(), page()).pipe(
      switchMap((result) => {
        if (result.content.length || !page()) return of(result);
        // The last row of the last page is gone: show the page before.
        page.set(Math.max(0, Math.ceil(result.totalElements / PAGE_SIZE) - 1));
        return source(filters(), page());
      }),
    ),
  );
  // Without this check, an answer that arrives late would fill the emptied table.
  const rows = computed(() => (editing() ? null : (data.value()?.content ?? null)));
  const reload = () => {
    if (!editing()) data.reload();
  };
  data.reload();

  return {
    filters: filters.asReadonly(),
    editing: editing.asReadonly(),
    /** null while editing or loading, so that "no result" is only said after a search. */
    rows,
    page: page.asReadonly(),
    total: computed(() => (editing() ? 0 : (data.value()?.totalElements ?? 0))),
    goTo: (target: number) => {
      page.set(target);
      reload();
    },
    error: computed(() => (editing() ? '' : data.error())),
    reload,
    set: (change: Partial<F>) => filters.update((f) => ({ ...f, ...change })),
    /** The button: "New search" in stage 1, "Search" in stage 2. */
    next: () => {
      if (!editing()) filters.set(defaults());
      data.value.set(null);
      page.set(0);
      editing.update((on) => !on);
      reload();
    },
  };
}
export type TableSearch = Pick<
  ReturnType<typeof tableSearch<object, unknown>>,
  'editing' | 'next' | 'error' | 'page' | 'total' | 'goTo'
>;

/** Refreshes while the browser tab is visible. */
export function refreshEvery(milliseconds: number, refresh: () => void) {
  const timer = setInterval(() => {
    if (!document.hidden) refresh();
  }, milliseconds);
  inject(DestroyRef).onDestroy(() => clearInterval(timer));
}

/** Gives a file received from the API to the browser, as a download. */
export function saveFile(content: Blob, name: string) {
  const link = document.createElement('a');
  link.href = URL.createObjectURL(content);
  link.download = name;
  link.click();
  URL.revokeObjectURL(link.href);
}

/** Limits of a day chosen with <input type="date">, as ISO texts. Empty stays empty. */
export const dayStart = (day: string) => day && new Date(`${day}T00:00`).toISOString();
export const dayEnd = (day: string) => day && new Date(`${day}T23:59:59.999`).toISOString();

/** Converts an ISO date to the format of <input type="datetime-local">, in local time. */
export function toLocalInput(date: Date): string {
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000);
  return local.toISOString().slice(0, 16);
}
