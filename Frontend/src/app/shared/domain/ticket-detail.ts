import { PriorityName, TicketStatus } from './enums';

export interface TicketActions {
  statuses: TicketStatus[];
  canChangePriority: boolean;
  canAssign: boolean;
  canComment: boolean;
  canCommentInternally: boolean;
  canUseSuggestions: boolean;
}

export interface TicketSla {
  responseDueAt: string | null;
  resolutionDueAt: string | null;
  firstResponseAt: string | null;
  atRisk: boolean;
  breached: boolean;
}

export interface TicketDetail {
  id: number;
  code: string;
  title: string;
  description: string;
  status: TicketStatus;
  priorityId: number | null;
  priority: PriorityName | null;
  categoryId: number | null;
  categoryName: string | null;
  requester: {
    id: number;
    fullName: string;
    email: string;
    customerId: number | null;
    customerName: string | null;
  };
  technician: { id: number; fullName: string } | null;
  solution: string | null;
  requiresReview: boolean;
  sla: TicketSla | null;
  createdAt: string;
  updatedAt: string;
  resolvedAt: string | null;
  closedAt: string | null;
  actions: TicketActions;
}
