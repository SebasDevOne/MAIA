import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Page, PageRequest } from '@shared/domain/models';
import { TicketDetail } from '@shared/domain/ticket-detail';
import { APP_CONFIG } from '@shared/util/app-config';
import { toPage, toParams } from '@shared/util/http';
import { map, Observable } from 'rxjs';
import { AgentDecision, AgentSetting, PendingReview, ReviewRequest } from '../models/agent.models';

@Injectable({ providedIn: 'root' })
export class AgentService {
  private readonly http = inject(HttpClient);
  private readonly api = inject(APP_CONFIG).apiUrl;
  private readonly base = `${this.api}/agent`;

  pending(page: PageRequest): Observable<Page<PendingReview>> {
    return this.http
      .get<PendingReview[]>(`${this.base}/decisions/pending`, {
        params: toParams({ page: page.page, size: page.size }),
        observe: 'response',
      })
      .pipe(map(toPage));
  }

  decisions(ticketId: number): Observable<AgentDecision[]> {
    return this.http.get<AgentDecision[]>(`${this.base}/decisions`, {
      params: toParams({ ticketId }),
    });
  }

  ticket(ticketId: number): Observable<TicketDetail> {
    return this.http.get<TicketDetail>(`${this.api}/tickets/${ticketId}`);
  }

  review(id: number, body: ReviewRequest): Observable<void> {
    return this.http.put<void>(`${this.base}/decisions/${id}/review`, body);
  }

  assign(ticketId: number, technicianId: number): Observable<void> {
    return this.http.post<void>(`${this.base}/tickets/${ticketId}/assignment`, { technicianId });
  }

  settings(): Observable<AgentSetting[]> {
    return this.http.get<AgentSetting[]>(`${this.base}/settings`);
  }

  updateSetting(key: string, value: string): Observable<AgentSetting> {
    return this.http.put<AgentSetting>(`${this.base}/settings/${encodeURIComponent(key)}`, {
      value,
    });
  }
}
