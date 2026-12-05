export type DecisionType =
  'TRIAGE' | 'ASSIGNMENT' | 'REASSIGNMENT' | 'ESCALATION' | 'SUGGESTION' | 'HANDOFF';

export type ReviewStatus = 'NOT_REQUIRED' | 'PENDING' | 'CONFIRMED' | 'CORRECTED';

export interface AgentDecision {
  id: number;
  ticketId: number;
  type: DecisionType;
  justification: string;
  confidence: number;
  reviewStatus: ReviewStatus;
  payload: Record<string, unknown>;
  createdAt: string;
}

export interface PendingReview extends AgentDecision {
  ticketCode: string;
  ticketTitle: string;
  ticketStatus: string;
}

export type ReviewRequest =
  { action: 'CONFIRMED' } | { action: 'CORRECTED'; categoryId: number; priorityId?: number };

export interface AgentSetting {
  key: string;
  value: string;
  description: string | null;
  updatedAt: string | null;
}
