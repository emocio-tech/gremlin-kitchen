import { DestroyRef, Injectable, Signal, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationError, NavigationStart, Router } from '@angular/router';

/** Remembers the url of a failed navigation (e.g. lazy chunk load failure) so the shell can offer a retry. */
@Injectable({ providedIn: 'root' })
export class NavigationErrorService {
  private readonly router = inject(Router);

  private readonly failed = signal<string | null>(null);
  readonly failedUrl: Signal<string | null> = this.failed.asReadonly();

  constructor() {
    this.router.events.pipe(takeUntilDestroyed(inject(DestroyRef))).subscribe((event) => {
      if (event instanceof NavigationError) {
        this.report(event.url);
      } else if (event instanceof NavigationStart) {
        this.clear();
      }
    });
  }

  report(url: string): void {
    this.failed.set(url);
  }

  clear(): void {
    this.failed.set(null);
  }

  /** Clears the error and navigates again to the failed url; resolves to false if it fails again. */
  async retry(): Promise<boolean> {
    const url = this.failed();
    if (url === null) {
      return false;
    }
    this.clear();
    try {
      return await this.router.navigateByUrl(url);
    } catch {
      return false;
    }
  }
}

/** Ready to plug into `withNavigationErrorHandler`; runs in an injection context. */
export function handleNavigationError(error: NavigationError): void {
  inject(NavigationErrorService).report(error.url);
}
