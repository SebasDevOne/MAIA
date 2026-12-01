import { DestroyRef, inject, Injectable } from '@angular/core';
import { TicketStatus } from '@shared/domain/enums';
import { MyTicket } from '../models/ticket.models';
import { PagedList } from '@core/http/paged-list';
import { TicketsApi } from './tickets.api';

/** Estado de "mis tickets" (cliente). Se provee en la ruta. */
@Injectable()
export class MyTicketsStore {
  private readonly api = inject(TicketsApi);

  readonly list = new PagedList<MyTicket, TicketStatus | null>(
    (status, page, size) => this.api.mine(status, { page, size }),
    20,
    inject(DestroyRef),
  );
}
