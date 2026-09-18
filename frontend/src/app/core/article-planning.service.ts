import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';

import {
  ArticlePlanningParametersRequest,
  ArticlePlanningParametersResponse,
} from './article-planning.models';

@Injectable({ providedIn: 'root' })
export class ArticlePlanningService {
  private readonly http = inject(HttpClient);

  getParameters(articleId: string) {
    return this.http.get<ArticlePlanningParametersResponse>(`/api/articles/${articleId}/planning`);
  }

  updateParameters(articleId: string, payload: ArticlePlanningParametersRequest) {
    return this.http.put<ArticlePlanningParametersResponse>(`/api/articles/${articleId}/planning`, payload);
  }
}
