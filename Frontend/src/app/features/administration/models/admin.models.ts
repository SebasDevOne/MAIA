import { RoleName } from '@shared/domain/enums';

/** `GET /administration/categories` (solo activas). */
export interface Category {
  id: number;
  name: string;
  description: string | null;
  minSupportLevel: number;
  active: boolean;
}

export interface CategoryRequest {
  name: string;
  description: string | null;
  minSupportLevel: number;
}

/** `GET /administration/customer-types`. El backend guarda el nombre en mayúsculas. */
export interface CustomerType {
  id: number;
  name: string;
  priorityFactor: number;
  active: boolean;
}

export interface CustomerTypeRequest {
  name: string;
  priorityFactor: number;
}

/** `GET /administration/customers`. El tipo y el factor son de solo lectura. */
export interface Customer {
  id: number;
  name: string;
  taxId: string | null;
  customerTypeId: number | null;
  customerTypeName: string | null;
  priorityFactor: number | null;
  active: boolean;
}

export interface CustomerRequest {
  name: string;
  taxId: string | null;
  customerTypeId: number | null;
}

/** `GET /administration/technicians`. El id del técnico es el del usuario (`userId`). */
export interface Technician {
  userId: number;
  fullName: string;
  email: string;
  phone: string | null;
  supportLevel: number;
  maxCapacity: number;
  available: boolean;
  active: boolean;
}

export interface CreateTechnicianRequest {
  fullName: string;
  email: string;
  phone: string | null;
  password: string;
  supportLevel: number;
  maxCapacity: number;
}

/** El PUT reemplaza todo: si se omite `available`, el técnico queda no disponible. */
export interface UpdateTechnicianRequest {
  fullName: string;
  email: string;
  phone: string | null;
  supportLevel: number;
  maxCapacity: number;
  available: boolean;
}

/** `GET /administration/technicians/{id}/skills` */
export interface TechnicianSkill {
  technicianId: number;
  categoryId: number;
  categoryName: string;
  skillLevel: number;
}

/** `GET /administration/sla-rules`: una regla por prioridad, no se eliminan. */
export interface SlaRule {
  id: number;
  priorityId: number;
  priorityName: string;
  responseMinutes: number;
  resolutionMinutes: number;
  alertThresholdPct: number;
  escalationThresholdPct: number;
  maxAutoReassignments: number;
}

export interface SlaRuleValues {
  responseMinutes: number;
  resolutionMinutes: number;
  alertThresholdPct: number;
  escalationThresholdPct: number;
  maxAutoReassignments: number;
}

export interface CreateSlaRuleRequest extends SlaRuleValues {
  priorityId: number;
}

/** `GET /administration/articles` */
export interface Article {
  id: number;
  categoryId: number;
  categoryName: string;
  title: string;
  content: string;
  active: boolean;
  createdAt: string;
}

export interface ArticleRequest {
  categoryId: number;
  title: string;
  content: string;
}

/** `GET /administration/users` (paginado con `X-Total-Count`). */
export interface AdminUser {
  id: number;
  fullName: string;
  email: string;
  role: RoleName;
  active: boolean;
  customerId: number | null;
  customerName: string | null;
  createdAt: string;
}

/** Los técnicos no se crean aquí, sino en `technicians`. */
export type CreatableRole = Exclude<RoleName, 'TECHNICIAN'>;

export interface CreateUserRequest {
  fullName: string;
  email: string;
  password: string;
  role: CreatableRole;
  customerId: number | null;
}

export interface ChangeRoleRequest {
  role: RoleName;
  customerId: number | null;
  supportLevel: number | null;
  maxCapacity: number | null;
}

export interface UserFilters {
  role: RoleName | null;
  active: boolean | null;
  q: string;
}

/** Recursos con borrado lógico que se listan y reactivan en `archived/{recurso}`. */
export const ARCHIVED_RESOURCES = [
  'categories',
  'customer-types',
  'customers',
  'technicians',
  'articles',
] as const;
export type ArchivedResource = (typeof ARCHIVED_RESOURCES)[number];

export const ARCHIVED_LABELS: Record<ArchivedResource, string> = {
  categories: 'Categorías',
  'customer-types': 'Tipos de cliente',
  customers: 'Clientes',
  technicians: 'Técnicos',
  articles: 'Artículos',
};

/** `GET /administration/archived/{recurso}` */
export interface ArchivedRecord {
  id: number;
  name: string;
}

/** Niveles de soporte de técnicos y categorías (1 a 3). */
export const SUPPORT_LEVELS = [1, 2, 3] as const;

/** Niveles de una especialidad (1 a 5). */
export const SKILL_LEVELS = [1, 2, 3, 4, 5] as const;
