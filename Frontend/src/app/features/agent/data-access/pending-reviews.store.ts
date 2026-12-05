import { DestroyRef, inject, Injectable } from '@angular/core';
import { PagedList } from '@core/http/paged-list';
import { PendingReview } from '../models/agent.models';
import { AgentService } from './agent.service';

@Injectable()
export class PendingReviewsStore {
  private readonly api = inject(AgentService);
  readonly list = new PagedList<PendingReview, null>(
    (_query, page, size) => this.api.pending({ page, size }),
    20,
    inject(DestroyRef),
  );
}
