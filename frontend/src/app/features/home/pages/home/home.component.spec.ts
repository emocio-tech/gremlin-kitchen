import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { HealthState, HealthStateService } from '../../../../core/health/health-state.service';
import { HomeComponent } from './home.component';

class FakeHealthStateService {
  private readonly state = signal<HealthState>('checking');
  readonly healthState = this.state.asReadonly();

  setState(state: HealthState): void {
    this.state.set(state);
  }
}

describe('HomeComponent', () => {
  let fakeHealthStateService: FakeHealthStateService;

  beforeEach(async () => {
    fakeHealthStateService = new FakeHealthStateService();

    await TestBed.configureTestingModule({
      imports: [HomeComponent],
      providers: [{ provide: HealthStateService, useValue: fakeHealthStateService }],
    }).compileComponents();
  });

  it('should render the Gremlin Kitchen home page title', async () => {
    const fixture = TestBed.createComponent(HomeComponent);
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Gremlin Kitchen');
  });

  it('should display a checking message while the health state is "checking"', async () => {
    fakeHealthStateService.setState('checking');
    const fixture = TestBed.createComponent(HomeComponent);
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Vérification');
  });

  it('should display an available message when the health state is "up"', async () => {
    fakeHealthStateService.setState('up');
    const fixture = TestBed.createComponent(HomeComponent);
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('disponible');
    expect(compiled.textContent).not.toContain('indisponible');
  });

  it('should display an unavailable message when the health state is "down"', async () => {
    fakeHealthStateService.setState('down');
    const fixture = TestBed.createComponent(HomeComponent);
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('indisponible');
  });
});
