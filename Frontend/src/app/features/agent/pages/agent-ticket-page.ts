import { DecimalPipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  numberAttribute,
} from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Badge } from '@shared/ui/badge';
import { PageHeader } from '@shared/ui/page-header';
import { Alert, Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { DateTimePipe } from '@shared/util/date-time';
import { DecisionPayload } from '../components/decision-payload';
import { ReviewForm } from '../components/review-form';
import { AgentTicketStore } from '../data-access/agent-ticket.store';

@Component({
  selector: 'app-agent-ticket-page',
  imports: [
    RouterLink,
    DecimalPipe,
    ReactiveFormsModule,
    Badge,
    PageHeader,
    Alert,
    Empty,
    ErrorState,
    Loading,
    DateTimePipe,
    DecisionPayload,
    ReviewForm,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './agent-ticket-page.html',
})
export class AgentTicketPage {
  readonly id = input.required({ transform: numberAttribute });
  protected readonly store = inject(AgentTicketStore);
  protected readonly technician = new FormControl<number | null>(null, Validators.required);
  protected readonly assignmentForm = new FormGroup({ technician: this.technician });
  protected assignmentSubmitted = false;

  constructor() {
    effect(() => {
      const id = this.id();
      if (Number.isSafeInteger(id) && id > 0) {
        this.technician.reset();
        this.assignmentSubmitted = false;
        this.store.open(id);
      }
    });
  }

  protected validId(): boolean {
    return Number.isSafeInteger(this.id()) && this.id() > 0;
  }

  protected assign(): void {
    this.assignmentSubmitted = true;
    const id = this.technician.value;
    const ticket = this.store.ticket();
    const tech = this.store.technicians().find((item) => item.userId === id);
    if (
      !ticket?.actions.canAssign ||
      !tech ||
      !tech.available ||
      tech.currentLoad >= tech.maxCapacity ||
      tech.userId === ticket.technician?.id
    ) {
      this.technician.setErrors({ unavailable: true });
      return;
    }
    this.store.assign(tech.userId);
  }
}
