import { HttpErrorResponse, HttpInterceptorFn, HttpResponse } from '@angular/common/http';
import { delay, dematerialize, materialize, of, throwError } from 'rxjs';
import { MockServer, Problem } from './mock-server';

const LATENCY_MS = 200;
let server: MockServer | undefined;

/**
 * Answers every /api request inside the browser.
 * Remove it from app.config.ts to use the real gateway: nothing else has to change.
 */
export const mockApiInterceptor: HttpInterceptorFn = (request, next) => {
  const path = new URL(request.url, location.origin).pathname;
  if (!path.startsWith('/api/')) return next(request);

  server ??= new MockServer(localStorage);
  const userId = request.headers.get('Authorization')?.replace('Bearer demo-', '') ?? null;
  const query = Object.fromEntries(
    request.params.keys().map((key) => [key, request.params.get(key) ?? '']),
  );

  try {
    const body = server.handle(request.method, path, request.body, userId, query);
    return of(new HttpResponse({ status: 200, body, url: request.url })).pipe(delay(LATENCY_MS));
  } catch (error) {
    if (!(error instanceof Problem)) throw error;
    const { status, detail, code } = error;
    return throwError(
      () => new HttpErrorResponse({ status, url: request.url, error: { status, detail, code } }),
    ).pipe(materialize(), delay(LATENCY_MS), dematerialize());
  }
};
