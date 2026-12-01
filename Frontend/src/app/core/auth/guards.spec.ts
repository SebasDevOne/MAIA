import { computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Route, Router, UrlSegment, UrlTree } from '@angular/router';
import { RoleName } from '@shared/domain/enums';
import { authGuard, guestGuard, roleGuard } from './guards';
import { homePathFor, safeReturnUrl } from './home-path';
import { SessionService } from './session.service';

class FakeSession {
  readonly roleSig = signal<RoleName | null>(null);
  readonly isAuthenticated = computed(() => this.roleSig() !== null);
  readonly role = this.roleSig.asReadonly();
  homePath = () => homePathFor(this.roleSig());
}

describe('guards', () => {
  let session: FakeSession;
  let router: Router;
  const route: Route = {};
  const segments = [new UrlSegment('tickets', {}), new UrlSegment('5', {})];

  beforeEach(() => {
    session = new FakeSession();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: SessionService, useValue: session }],
    });
    router = TestBed.inject(Router);
  });

  const run = <T>(fn: () => T) => TestBed.runInInjectionContext(fn);
  const asUrl = (r: unknown) => (r instanceof UrlTree ? router.serializeUrl(r) : r);

  it('authGuard sin sesión lleva a login con returnUrl', () => {
    expect(asUrl(run(() => authGuard(route, segments)))).toBe('/ingresar?returnUrl=%2Ftickets%2F5');
  });

  it('authGuard con sesión deja pasar', () => {
    session.roleSig.set('CUSTOMER');
    expect(run(() => authGuard(route, segments))).toBe(true);
  });

  it.each<[RoleName, boolean]>([
    ['ADMIN', true],
    ['SUPERVISOR', true],
    ['TECHNICIAN', false],
    ['CUSTOMER', false],
  ])('roleGuard(ADMIN, SUPERVISOR) con %s → %s', (role, allowed) => {
    session.roleSig.set(role);
    const result = run(() => roleGuard('ADMIN', 'SUPERVISOR')(route, segments));
    expect(asUrl(result)).toBe(allowed ? true : '/sin-permiso');
  });

  it('roleGuard sin sesión lleva a login', () => {
    expect(asUrl(run(() => roleGuard('ADMIN')(route, segments)))).toMatch(/^\/ingresar/);
  });

  it('guestGuard manda a la portada del rol', () => {
    expect(run(() => guestGuard(route, []))).toBe(true);
    session.roleSig.set('CUSTOMER');
    expect(asUrl(run(() => guestGuard(route, [])))).toBe('/mis-tickets');
    session.roleSig.set('TECHNICIAN');
    expect(asUrl(run(() => guestGuard(route, [])))).toBe('/tickets');
  });

  it('safeReturnUrl solo acepta rutas internas', () => {
    expect(safeReturnUrl('/tickets/5?x=1')).toBe('/tickets/5?x=1');
    expect(safeReturnUrl('https://malo.com')).toBeNull();
    expect(safeReturnUrl('//malo.com')).toBeNull();
    expect(safeReturnUrl('/\\malo.com')).toBeNull();
    expect(safeReturnUrl('/ingresar')).toBeNull();
    expect(safeReturnUrl(null)).toBeNull();
  });
});
