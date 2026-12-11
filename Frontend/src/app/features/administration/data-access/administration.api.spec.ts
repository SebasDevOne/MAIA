import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AdministrationApi } from './administration.api';

describe('AdministrationApi', () => {
  let api: AdministrationApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(AdministrationApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('el PUT de técnico envía todos los campos, incluido available', () => {
    const body = {
      fullName: 'Ana Ruiz',
      email: 'ana@maia.com',
      phone: null,
      supportLevel: 2,
      maxCapacity: 5,
      available: false,
    };
    api.updateTechnician(7, body).subscribe();
    const req = http.expectOne('/api/administration/technicians/7');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual(body);
    req.flush({});
  });

  it('desactivar es DELETE (borrado lógico)', () => {
    api.deactivateCustomer(3).subscribe();
    const req = http.expectOne('/api/administration/customers/3');
    expect(req.request.method).toBe('DELETE');
    req.flush(null);
  });

  it('usuarios: omite filtros vacíos y lee X-Total-Count', () => {
    let total = -1;
    api
      .users({ role: 'CUSTOMER', active: null, q: '  ' }, { page: 1, size: 20 })
      .subscribe((page) => (total = page.total));
    const req = http.expectOne((r) => r.url === '/api/administration/users');
    expect(req.request.params.get('role')).toBe('CUSTOMER');
    expect(req.request.params.has('active')).toBe(false);
    expect(req.request.params.has('q')).toBe(false);
    expect(req.request.params.get('page')).toBe('1');
    req.flush([], { headers: { 'X-Total-Count': '42' } });
    expect(total).toBe(42);
  });

  it('artículos filtra por categoría solo si hay una', () => {
    api.articles(null).subscribe();
    expect(http.expectOne('/api/administration/articles').request.params.keys()).toEqual([]);
    api.articles(4).subscribe();
    const req = http.expectOne((r) => r.url === '/api/administration/articles');
    expect(req.request.params.get('categoryId')).toBe('4');
  });

  it('reactivar usa archived/{recurso}/{id}/activate', () => {
    api.activate('customer-types', 9).subscribe();
    const req = http.expectOne('/api/administration/archived/customer-types/9/activate');
    expect(req.request.method).toBe('PUT');
    req.flush(null);
  });

  it('especialidad: PUT por categoría con skillLevel', () => {
    api.saveSkill(5, 2, 4).subscribe();
    const req = http.expectOne('/api/administration/technicians/5/skills/2');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ skillLevel: 4 });
    req.flush({});
  });
});
