import { TestBed } from '@angular/core/testing';
import { Observable, of } from 'rxjs';
import { HealthApiService } from './health-api.service';
import { HealthState, HealthStateService } from './health-state.service';

class FakeHealthApiService {
  private result: Observable<HealthState> = of('up');

  setResult(result: Observable<HealthState>): void {
    this.result = result;
  }

  checkHealth(): Observable<HealthState> {
    return this.result;
  }
}

describe('HealthStateService', () => {
  let fakeHealthApiService: FakeHealthApiService;

  function createService(): HealthStateService {
    TestBed.configureTestingModule({
      providers: [{ provide: HealthApiService, useValue: fakeHealthApiService }],
    });
    return TestBed.inject(HealthStateService);
  }

  beforeEach(() => {
    fakeHealthApiService = new FakeHealthApiService();
  });

  it('should expose "up" once the health API resolves with "up"', () => {
    fakeHealthApiService.setResult(of('up'));

    const service = createService();

    expect(service.healthState()).toBe('up');
  });

  it('should expose "down" once the health API resolves with "down"', () => {
    fakeHealthApiService.setResult(of('down'));

    const service = createService();

    expect(service.healthState()).toBe('down');
  });
});
