/** `GET /api/reports/summary`. */
export interface ReportSummary {
  totalTickets: number;
  openTickets: number;
  atRisk: number;
  breached: number;
  unassignedOpen: number;
  pendingReviews: number;
  suggestionsAccepted: number;
  suggestionsRejected: number;
  byStatus: Record<string, number>;
  byPriority: Record<string, number>;
}
