import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';

import { ArticleOption, InventoryBalance, InventoryKardexEntry, WarehouseOption } from './inventory.models';

@Injectable({ providedIn: 'root' })
export class InventoryService {
  private readonly http = inject(HttpClient);

  getArticles() {
    return this.http.get<ArticleOption[]>('/api/inventory/articles');
  }

  getWarehouses() {
    return this.http.get<WarehouseOption[]>('/api/inventory/warehouses');
  }

  getAvailableBalance(articleId: string, warehouseId: string) {
    return this.http.get<InventoryBalance>(`/api/inventory/balance?articleId=${articleId}&warehouseId=${warehouseId}`);
  }

  getKardex(articleId: string, warehouseId: string, from: string, to: string) {
    return this.http.get<InventoryKardexEntry[]>(
      `/api/inventory/kardex?articleId=${articleId}&warehouseId=${warehouseId}&from=${from}&to=${to}`,
    );
  }
}
