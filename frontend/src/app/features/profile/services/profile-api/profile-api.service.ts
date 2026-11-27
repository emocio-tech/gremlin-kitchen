import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, timeout } from 'rxjs';
import { API_BASE_URL } from '../../../../core/config/api-base-url';
import { Profile } from '../../../../core/contract/profile.models';

export const PROFILE_PATH = '/api/profile';
export const PROFILE_TIMEOUT_MS = 5000;

/** Reads and replaces the profile on the backend; errors (network, status >= 400, timeout) are propagated. */
@Injectable({ providedIn: 'root' })
export class ProfileApiService {
  private readonly http = inject(HttpClient);
  private readonly apiBaseUrl = inject(API_BASE_URL);

  getProfile(): Observable<Profile> {
    return this.http.get<Profile>(this.url()).pipe(timeout(PROFILE_TIMEOUT_MS));
  }

  /** Replaces the whole list (no merge); the answer is the list as stored by the server. */
  replaceProfile(allergens: readonly string[]): Observable<Profile> {
    const body: Profile = { allergens };
    return this.http.put<Profile>(this.url(), body).pipe(timeout(PROFILE_TIMEOUT_MS));
  }

  private url(): string {
    return `${this.apiBaseUrl}${PROFILE_PATH}`;
  }
}
