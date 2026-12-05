import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { CatalogService } from '@shared/data-access/catalog.service';
import { TechnicianLoad } from '@shared/domain/models';
import { APP_CONFIG } from '@shared/util/app-config';
import { Observable } from 'rxjs';
import { ReportSummary } from '../models/report.models';

@Injectable({ providedIn: 'root' })
export class ReportService {
  private readonly http = inject(HttpClient);
  private readonly api = inject(APP_CONFIG).apiUrl;
  private readonly catalog = inject(CatalogService);

  summary(): Observable<ReportSummary> {
    return this.http.get<ReportSummary>(`${this.api}/reports/summary`);
  }

  technicians(): Observable<TechnicianLoad[]> {
    return this.catalog.technicians();
  }
}
