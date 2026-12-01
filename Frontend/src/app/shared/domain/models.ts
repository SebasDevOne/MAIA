import { RoleName } from './enums';

/** Respuesta paginada: el cuerpo es un arreglo y el total llega en `X-Total-Count`. */
export interface Page<T> {
  items: T[];
  total: number;
}

export interface PageRequest {
  page: number;
  size: number;
}

/** `GET /api/me` */
export interface Profile {
  id: number;
  fullName: string;
  email: string;
  phone: string | null;
  role: RoleName;
  customerId: number | null;
  customerName: string | null;
}

/** `GET /api/catalog/categories` (solo activas) */
export interface CategoryOption {
  id: number;
  name: string;
  description: string | null;
}

/** `GET /api/catalog/priorities`, de menor a mayor */
export interface PriorityOption {
  id: number;
  name: string;
  level: number;
}

/** `GET /api/reports/technicians` */
export interface TechnicianLoad {
  userId: number;
  fullName: string;
  supportLevel: number;
  maxCapacity: number;
  currentLoad: number;
  available: boolean;
}
