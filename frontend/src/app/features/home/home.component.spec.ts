import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { HealthService, HealthState } from '../../core/health/health.service';
import { HomeComponent } from './home.component';

class FakeHealthService {
  private readonly state = signal<HealthState>('checking');
  readonly healthState = this.state.asReadonly();

  setState(state: HealthState): void {
    this.state.set(state);
  }
}

describe('HomeComponent', () => {
  let fakeHealthService: FakeHealthService;

  beforeEach(async () => {
    fakeHealthService = new FakeHealthService();

    await TestBed.configureTestingModule({
      imports: [HomeComponent],
      providers: [{ provide: HealthService, useValue: fakeHealthService }],
    }).compileComponents();
  });

  it('should render the Gremlin Kitchen home page title', async () => {
    const fixture = TestBed.createComponent(HomeComponent);
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Gremlin Kitchen');
  });

  it('should display a checking message while the health state is "checking"', async () => {
    fakeHealthService.setState('checking');
    const fixture = TestBed.createComponent(HomeComponent);
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Vérification');
  });

  it('should display an available message when the health state is "up"', async () => {
    fakeHealthService.setState('up');
    const fixture = TestBed.createComponent(HomeComponent);
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('disponible');
    expect(compiled.textContent).not.toContain('indisponible');
  });

  it('should display an unavailable message when the health state is "down"', async () => {
    fakeHealthService.setState('down');
    const fixture = TestBed.createComponent(HomeComponent);
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('indisponible');
  });
});
