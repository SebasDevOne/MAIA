import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { SessionService } from '@core/auth/session.service';
import { NotificationItem } from './notification.models';
import { NotificationService } from './notification.service';

describe('NotificationService', () => {
  const userId = signal<number | null>(null);
  const session = {
    profile: computed(() => (userId() === null ? null : { id: userId() })),
    isAuthenticated: computed(() => userId() !== null),
  };
  const item: NotificationItem = {
    id: 8,
    ticketId: 2,
    type: 'ASSIGNMENT',
    message: 'Asignado',
    read: false,
    createdAt: '2026-01-01T00:00:00Z',
  };
  let visibility: DocumentVisibilityState;
  let service: NotificationService;
  let http: HttpTestingController;

  beforeEach(() => {
    vi.useFakeTimers();
    userId.set(null);
    visibility = 'visible';
    vi.spyOn(document, 'visibilityState', 'get').mockImplementation(() => visibility);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: SessionService, useValue: session },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(NotificationService);
    TestBed.tick();
  });

  afterEach(() => {
    TestBed.resetTestingModule();
    http.verify();
    vi.restoreAllMocks();
    vi.useRealTimers();
  });

  function login(id = 1): void {
    userId.set(id);
    TestBed.tick();
  }

  it('consulta cada 30 segundos, pausa inmediatamente al ocultar y se reanuda al volver', () => {
    vi.advanceTimersByTime(60_000);
    http.expectNone('/api/notifications/unread-count');
    login();
    http.expectOne('/api/notifications/unread-count').flush({ unread: 2 });
    vi.advanceTimersByTime(29_999);
    http.expectNone('/api/notifications/unread-count');
    vi.advanceTimersByTime(1);
    const pending = http.expectOne('/api/notifications/unread-count');
    visibility = 'hidden';
    document.dispatchEvent(new Event('visibilitychange'));
    expect(pending.cancelled).toBe(true);
    vi.advanceTimersByTime(90_000);
    http.expectNone('/api/notifications/unread-count');
    visibility = 'visible';
    document.dispatchEvent(new Event('visibilitychange'));
    http.expectOne('/api/notifications/unread-count').flush({ unread: 3 });
    vi.advanceTimersByTime(30_000);
    http.expectOne('/api/notifications/unread-count').flush({ unread: 4 });
    expect(service.unreadCount()).toBe(4);
    userId.set(null);
    TestBed.tick();
    expect(service.unreadCount()).toBeNull();
    vi.advanceTimersByTime(60_000);
    http.expectNone('/api/notifications/unread-count');
  });

  it('cancela el sondeo al cambiar de cuenta o destruir el servicio', () => {
    login();
    const first = http.expectOne('/api/notifications/unread-count');
    login(2);
    expect(first.cancelled).toBe(true);
    const second = http.expectOne('/api/notifications/unread-count');
    expect(service.unreadCount()).toBeNull();
    TestBed.resetTestingModule();
    expect(second.cancelled).toBe(true);
    vi.advanceTimersByTime(60_000);
    http.expectNone('/api/notifications/unread-count');
  });

  it('no inicia oculto y cancela la petición en curso al cerrar sesión', () => {
    visibility = 'hidden';
    login();
    vi.advanceTimersByTime(60_000);
    http.expectNone('/api/notifications/unread-count');
    visibility = 'visible';
    document.dispatchEvent(new Event('visibilitychange'));
    const pending = http.expectOne('/api/notifications/unread-count');
    userId.set(null);
    TestBed.tick();
    expect(pending.cancelled).toBe(true);
    vi.advanceTimersByTime(60_000);
    http.expectNone('/api/notifications/unread-count');
  });

  it('respeta el contrato paginado y sincroniza el contador tras ambas acciones', () => {
    login();
    http.expectOne('/api/notifications/unread-count').flush({ unread: 3 });
    let total = 0;
    service.list(true, { page: 2, size: 20 }).subscribe((page) => (total = page.total));
    const list = http.expectOne((req) => req.url === '/api/notifications');
    expect(list.request.params.get('unread')).toBe('true');
    expect(list.request.params.get('page')).toBe('2');
    expect(list.request.params.get('size')).toBe('20');
    list.flush([item], { headers: { 'X-Total-Count': '41' } });
    expect(total).toBe(41);

    service.markRead(item).subscribe();
    const read = http.expectOne('/api/notifications/8/read');
    expect(read.request.method).toBe('PUT');
    read.flush(null, { status: 204, statusText: 'No Content' });
    expect(service.unreadCount()).toBe(2);
    http.expectOne('/api/notifications/unread-count').flush({ unread: 2 });

    service.markAllRead().subscribe();
    const all = http.expectOne('/api/notifications/read-all');
    expect(all.request.method).toBe('PUT');
    all.flush(null, { status: 204, statusText: 'No Content' });
    expect(service.unreadCount()).toBe(0);
    http.expectOne('/api/notifications/unread-count').flush({ unread: 0 });
  });

  it('conserva el último contador y expone el error para reintentar', () => {
    login();
    http.expectOne('/api/notifications/unread-count').flush({ unread: 5 });
    service.refreshCount();
    http
      .expectOne('/api/notifications/unread-count')
      .flush(null, { status: 503, statusText: 'Unavailable' });
    expect(service.unreadCount()).toBe(5);
    expect(service.countError()?.status).toBe(503);
    service.refreshCount();
    http.expectOne('/api/notifications/unread-count').flush({ unread: 6 });
    expect(service.countError()).toBeNull();
  });
});
