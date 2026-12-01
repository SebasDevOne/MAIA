import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { TicketStatus } from '@shared/domain/enums';
import { Page, PageRequest } from '@shared/domain/models';
import { APP_CONFIG } from '@shared/util/app-config';
import { toPage, toParams } from '@shared/util/http';
import { map, Observable } from 'rxjs';
import {
  CreatedTicket,
  CreateTicketRequest,
  MyTicket,
  NewComment,
  PriorityChangeRequest,
  StatusChangeRequest,
  TicketComment,
  TicketDetail,
  TicketFilter,
  TicketHistoryEntry,
  TicketSuggestion,
  TicketSummary,
} from '../models/ticket.models';

/** Todas las llamadas HTTP de tickets. Los componentes no usan HttpClient directamente. */
@Injectable({ providedIn: 'root' })
export class TicketsApi {
  private readonly http = inject(HttpClient);
  private readonly base = `${inject(APP_CONFIG).apiUrl}/tickets`;

  create(body: CreateTicketRequest): Observable<CreatedTicket> {
    return this.http.post<CreatedTicket>(this.base, body);
  }

  mine(status: TicketStatus | null, page: PageRequest): Observable<Page<MyTicket>> {
    return this.http
      .get<MyTicket[]>(`${this.base}/mine`, {
        params: toParams({ status, page: page.page, size: page.size }),
        observe: 'response',
      })
      .pipe(map(toPage));
  }

  search(filter: TicketFilter, page: PageRequest): Observable<Page<TicketSummary>> {
    return this.http
      .get<TicketSummary[]>(this.base, {
        params: toParams({ ...filter, page: page.page, size: page.size }),
        observe: 'response',
      })
      .pipe(map(toPage));
  }

  detail(id: number): Observable<TicketDetail> {
    return this.http.get<TicketDetail>(`${this.base}/${id}`);
  }

  history(id: number): Observable<TicketHistoryEntry[]> {
    return this.http.get<TicketHistoryEntry[]>(`${this.base}/${id}/history`);
  }

  comments(id: number): Observable<TicketComment[]> {
    return this.http.get<TicketComment[]>(`${this.base}/${id}/comments`);
  }

  addComment(id: number, body: NewComment): Observable<TicketComment> {
    return this.http.post<TicketComment>(`${this.base}/${id}/comments`, body);
  }

  changeStatus(id: number, body: StatusChangeRequest): Observable<TicketDetail> {
    return this.http.put<TicketDetail>(`${this.base}/${id}/status`, body);
  }

  changePriority(id: number, body: PriorityChangeRequest): Observable<TicketDetail> {
    return this.http.put<TicketDetail>(`${this.base}/${id}/priority`, body);
  }

  suggestions(id: number): Observable<TicketSuggestion[]> {
    return this.http.get<TicketSuggestion[]>(`${this.base}/${id}/suggestions`);
  }

  /** Genera (sin duplicar) y devuelve todas. */
  generateSuggestions(id: number): Observable<TicketSuggestion[]> {
    return this.http.post<TicketSuggestion[]>(`${this.base}/${id}/suggestions`, null);
  }

  respondSuggestion(id: number, suggestionId: number, accepted: boolean): Observable<void> {
    return this.http.put<void>(`${this.base}/${id}/suggestions/${suggestionId}`, { accepted });
  }
}
