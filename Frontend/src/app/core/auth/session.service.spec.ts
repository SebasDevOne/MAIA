import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { Profile } from '@shared/domain/models';
import { firstValueFrom } from 'rxjs';
import { authInterceptor } from './auth.interceptor';
import { SessionService } from './session.service';
import { fakeTokens, settle } from './testing';
import { REFRESH_TOKEN_KEY } from './token-storage';

const PROFILE: Profile = {
  id: 7,
  fullName: 'Ana Cliente',
  email: 'ana@acme.com',
  phone: null,
  role: 'CUSTOMER',
  customerId: 1,
  customerName: 'Acme',
};

describe('SessionService', () => {
  let session: SessionService;
  let http: HttpClient;
  let ctrl: HttpTestingController;
  let router: Router;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    session = TestBed.inject(SessionService);
    http = TestBed.inject(HttpClient);
    ctrl = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
    vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  });

  afterEach(() => ctrl.verify());

  async function loginAs(refresh = 'r1') {
    const done = session.login({ email: 'ana@acme.com', password: 'x' });
    ctrl.expectOne('/api/auth/login').flush(fakeTokens('a1', refresh));
    await settle();
    ctrl.expectOne('/api/me').flush(PROFILE);
    await done;
  }

  const unauthorized = { status: 401, statusText: 'Unauthorized' };

  it('login guarda el refresh, carga /me y queda autenticado', async () => {
    await loginAs();
    expect(session.isAuthenticated()).toBe(true);
    expect(session.role()).toBe('CUSTOMER');
    expect(localStorage.getItem(REFRESH_TOKEN_KEY)).toBe('r1');
  });

  it('peticiones concurrentes con 401 disparan una sola renovación y se reintentan', async () => {
    await loginAs();
    const results = Promise.all([
      firstValueFrom(http.get('/api/tickets')),
      firstValueFrom(http.get('/api/notifications/unread-count')),
    ]);
    await settle();
    ctrl.expectOne('/api/tickets').flush(null, unauthorized);
    ctrl.expectOne('/api/notifications/unread-count').flush(null, unauthorized);
    await settle();

    const refreshes = ctrl.match('/api/auth/refresh');
    expect(refreshes.length).toBe(1);
    expect(refreshes[0].request.body).toEqual({ refreshToken: 'r1' });
    expect(refreshes[0].request.headers.has('Authorization')).toBe(false);
    refreshes[0].flush(fakeTokens('a2', 'r2'));
    await settle();

    const retry1 = ctrl.expectOne('/api/tickets');
    const retry2 = ctrl.expectOne('/api/notifications/unread-count');
    expect(retry1.request.headers.get('Authorization')).toContain('sig-a2');
    expect(retry2.request.headers.get('Authorization')).toContain('sig-a2');
    retry1.flush([]);
    retry2.flush({ unread: 0 });
    await expect(results).resolves.toEqual([[], { unread: 0 }]);
    expect(localStorage.getItem(REFRESH_TOKEN_KEY)).toBe('r2');
  });

  it('reintenta una sola vez: si el reintento da 401 cierra la sesión y va a login', async () => {
    await loginAs();
    const result = firstValueFrom(http.get('/api/tickets'));
    await settle();
    ctrl.expectOne('/api/tickets').flush(null, unauthorized);
    await settle();
    ctrl.expectOne('/api/auth/refresh').flush(fakeTokens('a2', 'r2'));
    await settle();
    ctrl.expectOne('/api/tickets').flush(null, unauthorized);
    await expect(result).rejects.toMatchObject({ status: 401 });
    await settle();
    ctrl.expectNone('/api/auth/refresh');
    expect(session.isAuthenticated()).toBe(false);
    expect(localStorage.getItem(REFRESH_TOKEN_KEY)).toBeNull();
    expect(router.navigate).toHaveBeenCalledWith(['/ingresar'], expect.anything());
  });

  it('usa el refresh rotado por otra pestaña (lo relee dentro del candado)', async () => {
    await loginAs('r1');
    // Otra pestaña renovó mientras tanto y guardó r2.
    localStorage.setItem(REFRESH_TOKEN_KEY, 'r2');
    const ok = session.refresh(session.currentAccessToken());
    await settle();
    const req = ctrl.expectOne('/api/auth/refresh');
    expect(req.request.body).toEqual({ refreshToken: 'r2' });
    req.flush(fakeTokens('a3', 'r3'));
    await expect(ok).resolves.toBe(true);
    expect(localStorage.getItem(REFRESH_TOKEN_KEY)).toBe('r3');
  });

  it('si el refresh responde 401 limpia la sesión local', async () => {
    await loginAs();
    const result = firstValueFrom(http.get('/api/tickets'));
    await settle();
    ctrl.expectOne('/api/tickets').flush(null, unauthorized);
    await settle();
    ctrl.expectOne('/api/auth/refresh').flush({ detail: 'Refresh token invalido' }, unauthorized);
    await expect(result).rejects.toMatchObject({ status: 401 });
    expect(session.status()).toBe('anonymous');
    expect(localStorage.getItem(REFRESH_TOKEN_KEY)).toBeNull();
  });

  it('ante un error de red en el refresh no reintenta ni borra el token', async () => {
    await loginAs();
    const ok = session.refresh(session.currentAccessToken());
    await settle();
    ctrl.expectOne('/api/auth/refresh').error(new ProgressEvent('error'), { status: 0 });
    await expect(ok).resolves.toBe(false);
    await settle();
    ctrl.expectNone('/api/auth/refresh');
    expect(localStorage.getItem(REFRESH_TOKEN_KEY)).toBe('r1');
  });

  it('una petición que llega con token ya renovado no renueva otra vez', async () => {
    await loginAs();
    const stale = session.currentAccessToken();
    const first = session.refresh(stale);
    await settle();
    ctrl.expectOne('/api/auth/refresh').flush(fakeTokens('a2', 'r2'));
    await first;
    await expect(session.refresh(stale)).resolves.toBe(true);
    ctrl.expectNone('/api/auth/refresh');
  });

  it('restore usa el refresh guardado y carga /me', async () => {
    localStorage.setItem(REFRESH_TOKEN_KEY, 'r0');
    const done = session.restore();
    expect(session.status()).toBe('unknown');
    await settle();
    const req = ctrl.expectOne('/api/auth/refresh');
    expect(req.request.body).toEqual({ refreshToken: 'r0' });
    req.flush(fakeTokens('a1', 'r1'));
    await settle();
    ctrl.expectOne('/api/me').flush(PROFILE);
    await done;
    expect(session.isAuthenticated()).toBe(true);
  });

  it('restore sin token deja la sesión anónima sin llamar al servidor', async () => {
    await session.restore();
    expect(session.status()).toBe('anonymous');
  });

  it('cerrar sesión en otra pestaña (evento storage) la cierra aquí', async () => {
    await loginAs();
    localStorage.removeItem(REFRESH_TOKEN_KEY);
    window.dispatchEvent(new StorageEvent('storage', { key: REFRESH_TOKEN_KEY, newValue: null }));
    expect(session.isAuthenticated()).toBe(false);
    expect(router.navigateByUrl).toHaveBeenCalledWith('/ingresar');
  });

  it('logout envía el refresh sin Bearer y limpia', async () => {
    await loginAs();
    const done = session.logout();
    const req = ctrl.expectOne('/api/auth/logout');
    expect(req.request.body).toEqual({ refreshToken: 'r1' });
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush(null, { status: 204, statusText: 'No Content' });
    await done;
    expect(localStorage.getItem(REFRESH_TOKEN_KEY)).toBeNull();
  });
});
