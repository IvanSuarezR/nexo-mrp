import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

import { ArticlePlanningParametersRequest, LotSizingPolicy } from '../../core/article-planning.models';
import { ArticlePlanningService } from '../../core/article-planning.service';
import { InventoryService } from '../../core/inventory.service';

@Component({
  selector: 'app-inventory-planning',
  imports: [ReactiveFormsModule, MatCardModule, MatFormFieldModule, MatInputModule, MatButtonModule],
  templateUrl: './inventory-planning.html',
  styleUrl: './inventory-planning.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class InventoryPlanning {
  private readonly inventoryService = inject(InventoryService);
  private readonly articlePlanningService = inject(ArticlePlanningService);
  protected readonly articles = signal<Array<{ id: string; sku: string; name: string }>>([]);
  protected readonly saving = signal(false);
  protected readonly error = signal('');
  protected readonly form = new FormGroup({
    articleId: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    safetyStock: new FormControl(0, { nonNullable: true, validators: [Validators.min(0)] }),
    reorderPoint: new FormControl(0, { nonNullable: true, validators: [Validators.min(0)] }),
    minimumLot: new FormControl(0, { nonNullable: true, validators: [Validators.min(0)] }),
    lotMultiple: new FormControl(1, { nonNullable: true, validators: [Validators.min(0.0001)] }),
    lotSizingPolicy: new FormControl<LotSizingPolicy>('LOT_FOR_LOT', { nonNullable: true, validators: [Validators.required] }),
  });

  constructor() {
    this.loadArticles();
    this.form.controls.articleId.valueChanges.subscribe((articleId) => {
      if (articleId) {
        this.loadPlanning(articleId);
      }
    });
  }

  protected submit(): void {
    const { articleId, safetyStock, reorderPoint, minimumLot, lotMultiple, lotSizingPolicy } = this.form.getRawValue();

    if (!articleId) {
      this.error.set('Seleccione un artículo para continuar');
      return;
    }

    const validationErrors: string[] = [];
    if (safetyStock < 0) validationErrors.push('El stock de seguridad no puede ser negativo');
    if (reorderPoint < 0) validationErrors.push('El punto de reorden no puede ser negativo');
    if (minimumLot < 0) validationErrors.push('El lote mínimo no puede ser negativo');
    if (lotMultiple <= 0) validationErrors.push('El lote múltiplo debe ser mayor a cero');

    if (validationErrors.length > 0) {
      this.error.set(validationErrors[0]);
      return;
    }

    this.error.set('');
    this.saving.set(true);

    const payload: ArticlePlanningParametersRequest = {
      safetyStock,
      reorderPoint,
      minimumLot,
      lotMultiple,
      lotSizingPolicy,
    };

    this.articlePlanningService.updateParameters(articleId, payload).subscribe({
      next: () => {
        this.saving.set(false);
        this.error.set('');
      },
      error: () => {
        this.saving.set(false);
        this.error.set('No fue posible guardar los parámetros de planificación');
      },
    });
  }

  private loadArticles(): void {
    this.inventoryService.getArticles().subscribe({
      next: (articles) => {
        this.articles.set(articles);
        if (articles.length > 0) {
          this.form.controls.articleId.setValue(articles[0].id);
        }
      },
    });
  }

  private loadPlanning(articleId: string): void {
    this.articlePlanningService.getParameters(articleId).subscribe({
      next: (response) => {
        this.form.patchValue({
          articleId,
          safetyStock: response.safetyStock,
          reorderPoint: response.reorderPoint,
          minimumLot: response.minimumLot,
          lotMultiple: response.lotMultiple,
          lotSizingPolicy: response.lotSizingPolicy,
        });
        this.error.set('');
      },
      error: () => {
        this.error.set('No fue posible cargar los parámetros del artículo');
      },
    });
  }
}
