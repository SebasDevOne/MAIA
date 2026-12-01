import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { authInterceptor } from './auth.interceptor';
import { SessionService } from './session.service';
import { fakeTokens, settle } from './testing';

describe('authInterceptor', () => {
  let http: HttpClient;
  let ctrl: HttpTestingController;

  beforeEach(async () => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    ctrl = TestBed.inject(HttpTestingController);
    const session = TestBed.inject(SessionService);
    const done = session.login({ email: 'a@b.co', password: 'x' });
    ctrl.expectOne('/api/auth/login').flush(fakeTokens('a1', 'r1'));
    await settle();
    ctrl.expectOne('/api/me').flush({ id: 1, role: 'ADMIN', fullName: 'A', email: 'a@b.co' });
    await done;
  });

  afterEach(() => ctrl.verify());

  it.each(['/api/auth/login', '/api/auth/register', '/api/auth/refresh', '/api/auth/logout'])(
    '%s se envía sin Authorization aunque haya sesión',
    async (url) => {
      http.post(url, {}).subscribe();
      await settle();
      const req = ctrl.expectOne(url);
      expect(req.request.headers.has('Authorization')).toBe(false);
      req.flush({});
    },
  );

  it('logout-all y el resto de la API llevan Bearer', async () => {
    http.post('/api/auth/logout-all', null).subscribe();
    http.get('/api/tickets/5').subscribe();
    await settle();
    expect(ctrl.expectOne('/api/auth/logout-all').request.headers.get('Authorization')).toMatch(
      /^Bearer .+sig-a1$/,
    );
    expect(ctrl.expectOne('/api/tickets/5').request.headers.get('Authorization')).toMatch(
      /^Bearer /,
    );
    ctrl.match(() => true).forEach((r) => r.flush({}));
  });

  it('no envía el token a otros orígenes', async () => {
    http.get('https://example.com/data').subscribe();
    await settle();
    const req = ctrl.expectOne('https://example.com/data');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });

  it('un 403 no intenta renovar', async () => {
    let status = 0;
    http.get('/api/administration/users').subscribe({ error: (e) => (status = e.status) });
    await settle();
    ctrl
      .expectOne('/api/administration/users')
      .flush(null, { status: 403, statusText: 'Forbidden' });
    await settle();
    ctrl.expectNone('/api/auth/refresh');
    expect(status).toBe(403);
  });
});
