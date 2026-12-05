import { DestroyRef, inject, Injectable, signal } from '@angular/core';
import { AppError, toAppError } from '@core/http/app-error';
import { TechnicianLoad } from '@shared/domain/models';
import { Subscription } from 'rxjs';
import { ReportSummary } from '../models/report.models';
import { ReportService } from './report.service';

@Injectable()
export class DashboardStore {
  private readonly api = inject(ReportService);
  private summarySub?: Subscription;
  private techniciansSub?: Subscription;

  readonly summary = signal<ReportSummary | null>(null);
  readonly summaryLoading = signal(false);
  readonly summaryError = signal<AppError | null>(null);
  readonly technicians = signal<TechnicianLoad[] | null>(null);
  readonly techniciansLoading = signal(false);
  readonly techniciansError = signal<AppError | null>(null);

  constructor() {
    inject(DestroyRef).onDestroy(() => {
      this.summarySub?.unsubscribe();
      this.techniciansSub?.unsubscribe();
    });
  }

  load(): void {
    this.loadSummary();
    this.loadTechnicians();
  }

  loadSummary(): void {
    this.summarySub?.unsubscribe();
    this.summaryLoading.set(true);
    this.summaryError.set(null);
    this.summarySub = this.api.summary().subscribe({
      next: (summary) => {
        this.summary.set(summary);
        this.summaryLoading.set(false);
      },
      error: (error: unknown) => {
        this.summaryError.set(toAppError(error));
        this.summaryLoading.set(false);
      },
    });
  }

  loadTechnicians(): void {
    this.techniciansSub?.unsubscribe();
    this.techniciansLoading.set(true);
    this.techniciansError.set(null);
    this.techniciansSub = this.api.technicians().subscribe({
      next: (technicians) => {
        this.technicians.set(technicians);
        this.techniciansLoading.set(false);
      },
      error: (error: unknown) => {
        this.techniciansError.set(toAppError(error));
        this.techniciansLoading.set(false);
      },
    });
  }
}
