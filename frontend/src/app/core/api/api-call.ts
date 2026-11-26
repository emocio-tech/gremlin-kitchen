import { Signal, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Observable } from 'rxjs';
import { ApiError, toApiError } from './api-error';

export type ApiCallStatus = 'idle' | 'loading' | 'success' | 'error';

export interface ApiCall<T> {
  readonly status: Signal<ApiCallStatus>;
  readonly data: Signal<T | null>;
  readonly error: Signal<ApiError | null>;
  run(): void;
  retry(): void;
}

/**
 * Tracks the state of one API call. Must be created in an injection context:
 * the subscription ends when that context is destroyed.
 */
export function createApiCall<T>(source: () => Observable<T>): ApiCall<T> {
  const status = signal<ApiCallStatus>('idle');
  const data = signal<T | null>(null);
  const error = signal<ApiError | null>(null);
  const untilDestroyed = takeUntilDestroyed<T>();

  function run(): void {
    if (status() === 'loading') {
      return;
    }
    error.set(null);
    status.set('loading');
    source()
      .pipe(untilDestroyed)
      .subscribe({
        next: (value) => {
          data.set(value);
          status.set('success');
        },
        error: (failure: unknown) => {
          error.set(toApiError(failure));
          status.set('error');
        },
      });
  }

  return {
    status: status.asReadonly(),
    data: data.asReadonly(),
    error: error.asReadonly(),
    run,
    retry: run,
  };
}
