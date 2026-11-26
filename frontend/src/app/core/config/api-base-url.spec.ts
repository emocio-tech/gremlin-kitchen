import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { API_BASE_URL } from './api-base-url';

describe('API_BASE_URL', () => {
  it('defaults to the environment api base url', () => {
    expect(TestBed.inject(API_BASE_URL)).toBe(environment.apiBaseUrl);
    expect(TestBed.inject(API_BASE_URL)).toBe('http://localhost:8080');
  });

  it('can be overridden with a provider', () => {
    TestBed.configureTestingModule({
      providers: [{ provide: API_BASE_URL, useValue: 'http://example.test' }],
    });

    expect(TestBed.inject(API_BASE_URL)).toBe('http://example.test');
  });
});
