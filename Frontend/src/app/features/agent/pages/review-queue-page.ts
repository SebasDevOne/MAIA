import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Badge } from '@shared/ui/badge';
import { PageHeader } from '@shared/ui/page-header';
import { Paginator } from '@shared/ui/paginator';
import { Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { DateTimePipe } from '@shared/util/date-time';
import { PendingReviewsStore } from '../data-access/pending-reviews.store';

@Component({
  selector: 'app-review-queue-page',
  imports: [
    RouterLink,
    DecimalPipe,
    Badge,
    PageHeader,
    Paginator,
    Empty,
    ErrorState,
    Loading,
    DateTimePipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './review-queue-page.html',
})
export class ReviewQueuePage implements OnInit {
  protected readonly list = inject(PendingReviewsStore).list;

  ngOnInit(): void {
    this.list.load(null);
  }
}
