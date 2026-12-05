import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { SessionService } from '@core/auth/session.service';
import { Shell } from '@core/layout/shell';
import { NotificationsStore } from '../data-access/notifications.store';
import { NotificationsPage } from './notifications-page';

describe('notificaciones: página y campana', () => {
  const userId = signal<number | null>(1);
  const session = {
    profile: computed(() =>
      userId() === null
        ? null
        : {
            id: userId(),
            fullName: 'Ana',
            email: 'ana@example.com',
            role: 'ADMIN',
          },
    ),
    isAuthenticated: computed(() => userId() !== null),
    role: () => 'ADMIN',
    homePath: () => '/tickets',
  };
  const item = {
    id: 8,
    ticketId: 2,
    type: 'ASSIGNMENT',
    message: 'Ticket asignado',
    read: false,
    createdAt: '2026-01-01T00:00:00Z',
  };
  let http: HttpTestingController;

  beforeEach(() => {
    userId.set(1);
    vi.spyOn(document, 'visibilityState', 'get').mockReturnValue('visible');
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        NotificationsStore,
        { provide: SessionService, useValue: session },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    TestBed.resetTestingModule();
    http.verify();
    vi.restoreAllMocks();
  });

  function list() {
    return http.expectOne((req) => req.url === '/api/notifications');
  }

  function render() {
    const shell = TestBed.createComponent(Shell);
    const page = TestBed.createComponent(NotificationsPage);
    shell.detectChanges();
    page.detectChanges();
    TestBed.tick();
    return {
      shell,
      page,
      nav: shell.nativeElement as HTMLElement,
      el: page.nativeElement as HTMLElement,
    };
  }

  it('actualiza inmediatamente lista y badge al marcar individual y masivamente', () => {
    const { shell, page, nav, el } = render();
    http.expectOne('/api/notifications/unread-count').flush({ unread: 101 });
    list().flush([item], { headers: { 'X-Total-Count': '1' } });
    shell.detectChanges();
    page.detectChanges();
    const bell = nav.querySelector<HTMLAnchorElement>('a[href="/notificaciones"]')!;
    expect(bell.textContent).toContain('99+');
    expect(bell.getAttribute('aria-label')).toContain('101 no leídas');
    [...el.querySelectorAll('button')]
      .find((button) => button.textContent?.trim() === 'Marcar como leída')!
      .click();
    http
      .expectOne('/api/notifications/8/read')
      .flush(null, { status: 204, statusText: 'No Content' });
    shell.detectChanges();
    page.detectChanges();
    expect(bell.getAttribute('aria-label')).toContain('100 no leídas');
    expect(el.textContent).toContain('Leída');
    http.expectOne('/api/notifications/unread-count').flush({ unread: 100 });
    list().flush([{ ...item, read: true }], { headers: { 'X-Total-Count': '1' } });
    page.detectChanges();
    [...el.querySelectorAll('button')]
      .find((button) => button.textContent?.includes('Marcar todas'))!
      .click();
    http
      .expectOne('/api/notifications/read-all')
      .flush(null, { status: 204, statusText: 'No Content' });
    shell.detectChanges();
    expect(bell.getAttribute('aria-label')).toContain('0 no leídas');
    expect(bell.textContent).not.toContain('99+');
    http.expectOne('/api/notifications/unread-count').flush({ unread: 0 });
    list().flush([{ ...item, read: true }], { headers: { 'X-Total-Count': '1' } });
  });

  it('filtra, pagina, muestra errores y permite reintentar', () => {
    const { page, el } = render();
    http.expectOne('/api/notifications/unread-count').flush({ unread: 1 });
    list().flush([item], { headers: { 'X-Total-Count': '21' } });
    page.detectChanges();
    el.querySelector<HTMLButtonElement>('[aria-label="Página siguiente"]')!.click();
    const next = list();
    expect(next.request.params.get('page')).toBe('1');
    next.flush([item], { headers: { 'X-Total-Count': '21' } });
    page.detectChanges();
    const select = el.querySelector<HTMLSelectElement>('#notification-filter')!;
    select.selectedIndex = 1;
    select.dispatchEvent(new Event('change'));
    const filtered = list();
    expect(filtered.request.params.get('page')).toBe('0');
    expect(filtered.request.params.get('unread')).toBe('true');
    filtered.flush(null, { status: 503, statusText: 'Unavailable' });
    page.detectChanges();
    expect(el.textContent).toContain('Ocurrió un error en el servidor');
    el.querySelector<HTMLButtonElement>('app-error-state button')!.click();
    list().flush([], { headers: { 'X-Total-Count': '0' } });
    page.detectChanges();
    expect(el.textContent).toContain('No tienes notificaciones sin leer');
  });

  it('muestra errores de acciones sin modificar la lista ni el contador', () => {
    const { page, nav, shell, el } = render();
    http.expectOne('/api/notifications/unread-count').flush({ unread: 1 });
    list().flush([item], { headers: { 'X-Total-Count': '1' } });
    page.detectChanges();
    [...el.querySelectorAll('button')]
      .find((button) => button.textContent?.trim() === 'Marcar como leída')!
      .click();
    http
      .expectOne('/api/notifications/8/read')
      .flush(null, { status: 503, statusText: 'Unavailable' });
    page.detectChanges();
    shell.detectChanges();
    expect(el.textContent).toContain('Ocurrió un error en el servidor');
    expect(el.textContent).toContain('No leída');
    expect(nav.querySelector('a[href="/notificaciones"]')?.getAttribute('aria-label')).toContain(
      '1 no leídas',
    );
    http.expectNone('/api/notifications/unread-count');
  });

  it('elimina las leídas del filtro y vuelve a la página anterior cuando queda vacía', () => {
    const { page, shell, nav, el } = render();
    http.expectOne('/api/notifications/unread-count').flush({ unread: 21 });
    list().flush([item], { headers: { 'X-Total-Count': '21' } });
    page.detectChanges();
    const select = el.querySelector<HTMLSelectElement>('#notification-filter')!;
    select.selectedIndex = 1;
    select.dispatchEvent(new Event('change'));
    list().flush([item], { headers: { 'X-Total-Count': '21' } });
    page.detectChanges();
    el.querySelector<HTMLButtonElement>('[aria-label="Página siguiente"]')!.click();
    list().flush([item], { headers: { 'X-Total-Count': '21' } });
    page.detectChanges();
    [...el.querySelectorAll('button')]
      .find((button) => button.textContent?.trim() === 'Marcar como leída')!
      .click();
    http
      .expectOne('/api/notifications/8/read')
      .flush(null, { status: 204, statusText: 'No Content' });
    page.detectChanges();
    shell.detectChanges();
    expect(el.textContent).not.toContain('Ticket asignado');
    expect(nav.querySelector('a[href="/notificaciones"]')?.getAttribute('aria-label')).toContain(
      '20 no leídas',
    );
    http.expectOne('/api/notifications/unread-count').flush({ unread: 20 });
    const previous = list();
    expect(previous.request.params.get('page')).toBe('0');
    previous.flush([], { headers: { 'X-Total-Count': '0' } });
  });

  it('vacía la lista filtrada y actualiza la campana al marcar todas como leídas', () => {
    const { page, shell, nav, el } = render();
    http.expectOne('/api/notifications/unread-count').flush({ unread: 2 });
    list().flush([item], { headers: { 'X-Total-Count': '1' } });
    page.detectChanges();
    const select = el.querySelector<HTMLSelectElement>('#notification-filter')!;
    select.selectedIndex = 1;
    select.dispatchEvent(new Event('change'));
    list().flush([item], { headers: { 'X-Total-Count': '1' } });
    page.detectChanges();
    [...el.querySelectorAll('button')]
      .find((button) => button.textContent?.includes('Marcar todas'))!
      .click();
    http
      .expectOne('/api/notifications/read-all')
      .flush(null, { status: 204, statusText: 'No Content' });
    page.detectChanges();
    shell.detectChanges();
    expect(el.textContent).not.toContain('Ticket asignado');
    expect(nav.querySelector('a[href="/notificaciones"]')?.getAttribute('aria-label')).toContain(
      '0 no leídas',
    );
    http.expectOne('/api/notifications/unread-count').flush({ unread: 0 });
    list().flush([], { headers: { 'X-Total-Count': '0' } });
  });

  it('cancela la lista y una acción en curso al cerrar sesión', () => {
    const { page, el } = render();
    http.expectOne('/api/notifications/unread-count').flush({ unread: 1 });
    list().flush([item], { headers: { 'X-Total-Count': '1' } });
    page.detectChanges();
    [...el.querySelectorAll('button')]
      .find((button) => button.textContent?.trim() === 'Marcar como leída')!
      .click();
    const action = http.expectOne('/api/notifications/8/read');
    const store = TestBed.inject(NotificationsStore);
    store.load();
    const pending = list();
    userId.set(null);
    TestBed.tick();
    expect(action.cancelled).toBe(true);
    expect(pending.cancelled).toBe(true);
    expect(store.items()).toEqual([]);
    expect(store.busy()).toBe(false);
  });
});
