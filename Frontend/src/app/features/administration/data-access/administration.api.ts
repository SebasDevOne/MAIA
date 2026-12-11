import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Page, PageRequest } from '@shared/domain/models';
import { APP_CONFIG } from '@shared/util/app-config';
import { toPage, toParams } from '@shared/util/http';
import { map, Observable } from 'rxjs';
import {
  AdminUser,
  ArchivedRecord,
  ArchivedResource,
  Article,
  ArticleRequest,
  Category,
  CategoryRequest,
  ChangeRoleRequest,
  CreateSlaRuleRequest,
  CreateTechnicianRequest,
  CreateUserRequest,
  Customer,
  CustomerRequest,
  CustomerType,
  CustomerTypeRequest,
  SlaRule,
  SlaRuleValues,
  Technician,
  TechnicianSkill,
  UpdateTechnicianRequest,
  UserFilters,
} from '../models/admin.models';

/**
 * HTTP de Administración (`/api/administration/**`, solo ADMIN).
 * Los PUT reemplazan el recurso completo y DELETE es borrado lógico.
 */
@Injectable({ providedIn: 'root' })
export class AdministrationApi {
  private readonly http = inject(HttpClient);
  private readonly base = `${inject(APP_CONFIG).apiUrl}/administration`;

  // Categorías
  categories(): Observable<Category[]> {
    return this.http.get<Category[]>(`${this.base}/categories`);
  }
  createCategory(body: CategoryRequest): Observable<Category> {
    return this.http.post<Category>(`${this.base}/categories`, body);
  }
  updateCategory(id: number, body: CategoryRequest): Observable<Category> {
    return this.http.put<Category>(`${this.base}/categories/${id}`, body);
  }
  deactivateCategory(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/categories/${id}`);
  }

  // Tipos de cliente
  customerTypes(): Observable<CustomerType[]> {
    return this.http.get<CustomerType[]>(`${this.base}/customer-types`);
  }
  createCustomerType(body: CustomerTypeRequest): Observable<CustomerType> {
    return this.http.post<CustomerType>(`${this.base}/customer-types`, body);
  }
  updateCustomerType(id: number, body: CustomerTypeRequest): Observable<CustomerType> {
    return this.http.put<CustomerType>(`${this.base}/customer-types/${id}`, body);
  }
  deactivateCustomerType(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/customer-types/${id}`);
  }

  // Clientes
  customers(): Observable<Customer[]> {
    return this.http.get<Customer[]>(`${this.base}/customers`);
  }
  createCustomer(body: CustomerRequest): Observable<Customer> {
    return this.http.post<Customer>(`${this.base}/customers`, body);
  }
  updateCustomer(id: number, body: CustomerRequest): Observable<Customer> {
    return this.http.put<Customer>(`${this.base}/customers/${id}`, body);
  }
  deactivateCustomer(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/customers/${id}`);
  }

  // Técnicos y especialidades
  technicians(): Observable<Technician[]> {
    return this.http.get<Technician[]>(`${this.base}/technicians`);
  }
  createTechnician(body: CreateTechnicianRequest): Observable<Technician> {
    return this.http.post<Technician>(`${this.base}/technicians`, body);
  }
  updateTechnician(id: number, body: UpdateTechnicianRequest): Observable<Technician> {
    return this.http.put<Technician>(`${this.base}/technicians/${id}`, body);
  }
  deactivateTechnician(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/technicians/${id}`);
  }
  skills(technicianId: number): Observable<TechnicianSkill[]> {
    return this.http.get<TechnicianSkill[]>(`${this.base}/technicians/${technicianId}/skills`);
  }
  /** Crea la especialidad o cambia su nivel (idempotente por categoría). */
  saveSkill(technicianId: number, categoryId: number, skillLevel: number): Observable<TechnicianSkill> {
    return this.http.put<TechnicianSkill>(
      `${this.base}/technicians/${technicianId}/skills/${categoryId}`,
      { skillLevel },
    );
  }
  removeSkill(technicianId: number, categoryId: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/technicians/${technicianId}/skills/${categoryId}`);
  }

  // Reglas SLA (sin eliminar)
  slaRules(): Observable<SlaRule[]> {
    return this.http.get<SlaRule[]>(`${this.base}/sla-rules`);
  }
  createSlaRule(body: CreateSlaRuleRequest): Observable<SlaRule> {
    return this.http.post<SlaRule>(`${this.base}/sla-rules`, body);
  }
  updateSlaRule(id: number, body: SlaRuleValues): Observable<SlaRule> {
    return this.http.put<SlaRule>(`${this.base}/sla-rules/${id}`, body);
  }

  // Artículos
  articles(categoryId: number | null): Observable<Article[]> {
    return this.http.get<Article[]>(`${this.base}/articles`, { params: toParams({ categoryId }) });
  }
  createArticle(body: ArticleRequest): Observable<Article> {
    return this.http.post<Article>(`${this.base}/articles`, body);
  }
  updateArticle(id: number, body: ArticleRequest): Observable<Article> {
    return this.http.put<Article>(`${this.base}/articles/${id}`, body);
  }
  deactivateArticle(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/articles/${id}`);
  }

  // Usuarios y roles
  users(filters: UserFilters, page: PageRequest): Observable<Page<AdminUser>> {
    return this.http
      .get<AdminUser[]>(`${this.base}/users`, {
        params: toParams({
          role: filters.role,
          active: filters.active,
          q: filters.q.trim(),
          page: page.page,
          size: page.size,
        }),
        observe: 'response',
      })
      .pipe(map(toPage));
  }
  createUser(body: CreateUserRequest): Observable<AdminUser> {
    return this.http.post<AdminUser>(`${this.base}/users`, body);
  }
  changeRole(id: number, body: ChangeRoleRequest): Observable<AdminUser> {
    return this.http.put<AdminUser>(`${this.base}/users/${id}/role`, body);
  }
  changeCustomer(id: number, customerId: number): Observable<AdminUser> {
    return this.http.put<AdminUser>(`${this.base}/users/${id}/customer`, { customerId });
  }
  setActive(id: number, active: boolean): Observable<AdminUser> {
    return this.http.put<AdminUser>(`${this.base}/users/${id}/active`, { active });
  }

  // Inactivos
  archived(resource: ArchivedResource): Observable<ArchivedRecord[]> {
    return this.http.get<ArchivedRecord[]>(`${this.base}/archived/${resource}`);
  }
  activate(resource: ArchivedResource, id: number): Observable<void> {
    return this.http.put<void>(`${this.base}/archived/${resource}/${id}/activate`, null);
  }
}
