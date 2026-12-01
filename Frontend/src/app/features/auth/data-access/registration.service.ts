import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { APP_CONFIG } from '@shared/util/app-config';
import { Observable } from 'rxjs';
import { RegistrationRequest, RegistrationResponse } from '../models/registration';

@Injectable({ providedIn: 'root' })
export class RegistrationService {
  private readonly http = inject(HttpClient);
  private readonly api = inject(APP_CONFIG).apiUrl;

  /** `POST /auth/register` (público, sin Bearer). No entrega tokens. */
  register(body: RegistrationRequest): Observable<RegistrationResponse> {
    return this.http.post<RegistrationResponse>(`${this.api}/auth/register`, body);
  }
}
