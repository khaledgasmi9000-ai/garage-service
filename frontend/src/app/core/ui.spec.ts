import { TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';
import { Page } from './models';
import { tableSearch } from './ui';

describe('Two-stage search of a table', () => {
  function setup() {
    const calls: { text: string; page: number; answer: Subject<Page<string>> }[] = [];
    const search = TestBed.runInInjectionContext(() =>
      tableSearch(
        () => ({ text: '' }),
        ({ text }, page) => {
          const answer = new Subject<Page<string>>();
          calls.push({ text, page, answer });
          return answer;
        },
      ),
    );
    return { calls, search };
  }

  it('opens locked, with the default filters and their data', () => {
    const { calls, search } = setup();
    calls[0].answer.next({ content: ['a', 'b'], totalElements: 2 });
    expect(search.editing()).toBe(false);
    expect(search.rows()).toEqual(['a', 'b']);
  });

  it('empties the table and only calls the API when Search is pressed', () => {
    const { calls, search } = setup();
    calls[0].answer.next({ content: ['a', 'b'], totalElements: 2 });
    search.next();
    expect(search.editing()).toBe(true);
    expect(search.rows()).toBeNull();
    search.set({ text: 'b' });
    search.reload(); // the automatic refresh
    expect(calls.length).toBe(1);

    search.next();
    expect(calls[1].text).toBe('b');
    expect(search.rows()).toBeNull();
    calls[1].answer.next({ content: ['b'], totalElements: 1 });
    expect(search.editing()).toBe(false);
    expect(search.rows()).toEqual(['b']);
  });

  it('resets the filters for a new search, and ignores a late answer', () => {
    const { calls, search } = setup();
    search.next();
    calls[0].answer.next({ content: ['late'], totalElements: 1 });
    expect(search.rows()).toBeNull();
    search.set({ text: 'b' });
    search.next();
    search.next();
    expect(search.filters()).toEqual({ text: '' });
  });

  it('changes page with the same filters, and starts again at the first page', () => {
    const { calls, search } = setup();
    calls[0].answer.next({ content: ['a'], totalElements: 25 });
    search.goTo(2);
    expect(calls[1].page).toBe(2);
    search.next();
    expect(search.total()).toBe(0);
    search.next();
    expect(calls[2].page).toBe(0);
  });

  it('shows the page before when the last page becomes empty', () => {
    const { calls, search } = setup();
    calls[0].answer.next({ content: ['a'], totalElements: 21 });
    search.goTo(2);
    calls[1].answer.next({ content: [], totalElements: 20 });
    expect(calls[2].page).toBe(1);
    calls[2].answer.next({ content: ['b'], totalElements: 20 });
    expect([search.page(), search.rows()]).toEqual([1, ['b']]);
  });
});
