import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatTableModule } from '@angular/material/table';

import { InventoryBalance, InventoryKardexEntry, ArticleOption, WarehouseOption } from '../../core/inventory.models';
import { InventoryService } from '../../core/inventory.service';

const formatDate = (offsetDays: number): string => {
  const date = new Date();
  date.setHours(0, 0, 0, 0);
  date.setDate(date.getDate() + offsetDays);
  return date.toISOString().slice(0, 10);
};

@Component({
  selector: 'app-inventory',
  imports: [ReactiveFormsModule, MatCardModule, MatTableModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  templateUrl: './inventory.html',
  styleUrl: './inventory.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Inventory {
  private readonly inventoryService = inject(InventoryService);
  protected readonly articles = signal<ArticleOption[]>([]);
  protected readonly warehouses = signal<WarehouseOption[]>([]);
  protected readonly entries = signal<InventoryKardexEntry[]>([]);
  protected readonly balance = signal<InventoryBalance | null>(null);
  protected readonly loading = signal(false);
  protected readonly displayedColumns = ['movementDate', 'referenceCode', 'movementType', 'quantity', 'balanceAfterMovement', 'notes'];

  protected readonly form = new FormGroup({
    articleId: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    warehouseId: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    from: new FormControl(formatDate(-30), { nonNullable: true, validators: [Validators.required] }),
    to: new FormControl(formatDate(0), { nonNullable: true, validators: [Validators.required] }),
  });

  constructor() {
    this.loadCatalog();
    this.refresh();
  }

  protected refresh(): void {
    const { articleId, warehouseId, from, to } = this.form.getRawValue();
    if (!articleId || !warehouseId || !from || !to) {
      this.form.markAllAsTouched();
      return;
    }

    this.loading.set(true);
    this.inventoryService.getAvailableBalance(articleId, warehouseId).subscribe({
      next: (response) => this.balance.set(response),
      error: () => this.balance.set(null),
    });

    this.inventoryService.getKardex(articleId, warehouseId, from, to).subscribe({
      next: (response) => this.entries.set(response),
      error: () => this.entries.set([]),
      complete: () => this.loading.set(false),
    });
  }

  protected formatAmount(value: number | string): string {
    const numericValue = Number(value ?? 0);
    return Number.isFinite(numericValue) ? numericValue.toLocaleString('es-BO', { maximumFractionDigits: 4 }) : '0';
  }

  protected formatType(type: string): string {
    return type === 'ENTRY' ? 'Entrada' : type === 'OUTPUT' ? 'Salida' : 'Ajuste';
  }

  protected formatDateValue(date: string): string {
    return new Date(`${date}T00:00:00`).toLocaleDateString('es-BO', { day: '2-digit', month: '2-digit', year: 'numeric' });
  }

  private loadCatalog(): void {
    this.inventoryService.getArticles().subscribe({
      next: (articles) => {
        this.articles.set(articles);
        if (articles.length > 0 && !this.form.controls.articleId.value) {
          this.form.controls.articleId.setValue(articles[0].id);
        }
      },
    });

    this.inventoryService.getWarehouses().subscribe({
      next: (warehouses) => {
        this.warehouses.set(warehouses);
        if (warehouses.length > 0 && !this.form.controls.warehouseId.value) {
          this.form.controls.warehouseId.setValue(warehouses[0].id);
        }
      },
    });
  }
}
