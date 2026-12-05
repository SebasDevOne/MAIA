import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { SessionService } from '@core/auth/session.service';
import { RoleName } from '@shared/domain/enums';
import { routes } from '../../app.routes';

describe('rutas de indicadores', () => {
  const role = signal<RoleName | null>(null);
  const session = {
    role: role.asReadonly(),
    isAuthenticated: computed(() => role() !== null),
    profile: computed(() =>
      role() ? { fullName: 'Usuario', email: 'u@example.com', role: role() } : null,
    ),
    homePath: () => '/tickets',
  };
  let router: Router;
  let http: HttpTestingController;

  beforeEach(() => {
    role.set(null);
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes, withComponentInputBinding()),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: SessionService, useValue: session },
      ],
    });
    router = TestBed.inject(Router);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it.each<[RoleName, string]>([
    ['ADMIN', '/indicadores'],
    ['ADMIN', '/reports'],
    ['ADMIN', '/reports/carga/detalle'],
    ['SUPERVISOR', '/indicadores'],
    ['SUPERVISOR', '/reports'],
    ['SUPERVISOR', '/reports/carga/detalle'],
  ])('permite a %s acceder a %s y conserva /indicadores como destino', async (userRole, path) => {
    role.set(userRole);
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(path);
    expect(router.url).toBe('/indicadores');
    http.expectOne('/api/reports/summary').flush({
      totalTickets: 0,
      openTickets: 0,
      atRisk: 0,
      breached: 0,
      unassignedOpen: 0,
      pendingReviews: 0,
      suggestionsAccepted: 0,
      suggestionsRejected: 0,
      byStatus: {},
      byPriority: {},
    });
    http.expectOne('/api/reports/technicians').flush([]);
  });

  it.each<[RoleName, string]>([
    ['TECHNICIAN', '/indicadores'],
    ['TECHNICIAN', '/reports'],
    ['TECHNICIAN', '/reports/carga'],
    ['CUSTOMER', '/indicadores'],
    ['CUSTOMER', '/reports'],
    ['CUSTOMER', '/reports/carga'],
  ])('rechaza a %s en %s', async (userRole, path) => {
    role.set(userRole);
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(path);
    expect(router.url).toBe('/sin-permiso');
    http.expectNone('/api/reports/summary');
    http.expectNone('/api/reports/technicians');
  });

  it.each(['/indicadores', '/reports', '/reports/carga'])('exige sesión en %s', async (path) => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(path);
    expect(router.url).toMatch(/^\/ingresar\?returnUrl=/);
    http.expectNone('/api/reports/summary');
  });
});
