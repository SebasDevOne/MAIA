import { DestroyRef, inject, Injectable } from '@angular/core';
import { PagedList } from '@core/http/paged-list';
import { TicketFilter, TicketSummary } from '../models/ticket.models';
import { TicketsApi } from './tickets.api';

/** Estado de la lista de tickets (A, S, T). Se provee en la ruta. */
@Injectable()
export class TicketListStore {
  private readonly api = inject(TicketsApi);

  readonly list = new PagedList<TicketSummary, TicketFilter>(
    (filter, page, size) => this.api.search(filter, { page, size }),
    20,
    inject(DestroyRef),
  );
}
