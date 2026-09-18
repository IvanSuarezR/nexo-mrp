import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { RolResponse } from '../models/rol.model';

@Injectable({ providedIn: 'root' })
export class RolesService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/roles`;

  getRoles(): Observable<RolResponse[]> {
    return this.http.get<RolResponse[]>(this.baseUrl);
  }
}
