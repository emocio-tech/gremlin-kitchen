import { HttpErrorResponse } from '@angular/common/http';
import {
  EnvironmentInjector,
  createEnvironmentInjector,
  runInInjectionContext,
} from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Observable, Subject } from 'rxjs';
import { createApiCall } from './api-call';

describe('createApiCall', () => {
  let source: Subject<string>;
  let sourceCalls: number;

  function create() {
    return TestBed.runInInjectionContext(() =>
      createApiCall<string>(() => {
        sourceCalls++;
        return source;
      }),
    );
  }

  beforeEach(() => {
    source = new Subject<string>();
    sourceCalls = 0;
  });

  it('starts idle without data nor error', () => {
    const call = create();

    expect(call.status()).toBe('idle');
    expect(call.data()).toBeNull();
    expect(call.error()).toBeNull();
    expect(sourceCalls).toBe(0);
  });

  it('goes idle -> loading -> success', () => {
    const call = create();

    call.run();
    expect(call.status()).toBe('loading');

    source.next('ok');
    source.complete();
    expect(call.status()).toBe('success');
    expect(call.data()).toBe('ok');
  });

  it('goes loading -> error with a classified error', () => {
    const call = create();

    call.run();
    source.error(new HttpErrorResponse({ status: 503, error: { code: 'SERVICE_UNAVAILABLE' } }));

    expect(call.status()).toBe('error');
    expect(call.error()).toEqual({ kind: 'CONTRACT', code: 'SERVICE_UNAVAILABLE' });
  });

  it('keeps data until the next success and clears the error on run', () => {
    const call = create();
    call.run();
    source.next('first');
    source.complete();

    source = new Subject<string>();
    call.run();
    expect(call.status()).toBe('loading');
    expect(call.data()).toBe('first');

    source.error(new Error('boom'));
    expect(call.data()).toBe('first');
    expect(call.error()).toEqual({ kind: 'UNEXPECTED' });

    source = new Subject<string>();
    call.retry();
    expect(call.error()).toBeNull();
    expect(call.status()).toBe('loading');

    source.next('second');
    source.complete();
    expect(call.data()).toBe('second');
  });

  it('ignores run and retry while loading', () => {
    const call = create();

    call.run();
    call.run();
    call.retry();

    expect(sourceCalls).toBe(1);
  });

  it('exposes read-only signals', () => {
    const call = create();

    expect('set' in call.status).toBe(false);
    expect('set' in call.data).toBe(false);
    expect('set' in call.error).toBe(false);
  });

  it('unsubscribes when the injection context is destroyed', () => {
    const injector = createEnvironmentInjector([], TestBed.inject(EnvironmentInjector));
    let unsubscribed = false;
    const call = runInInjectionContext(injector, () =>
      createApiCall<string>(
        () =>
          new Observable<string>(() => () => {
            unsubscribed = true;
          }),
      ),
    );

    call.run();
    expect(unsubscribed).toBe(false);

    injector.destroy();
    expect(unsubscribed).toBe(true);
  });
});
