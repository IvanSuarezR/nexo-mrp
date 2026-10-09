import { CommonModule } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { ArticuloResponse } from '../../../shared/models/articulo.models';
import {
  ParametroPlanificacionResponse,
  PoliticaLote,
  POLITICAS_LOTE,
  UpdateParametroPlanificacionRequest,
} from '../../../shared/models/planificacion.model';
import { ArticulosService } from '../../articulos/services/articulos.service';

/**
 * Vista de parámetros de planificación por artículo (HU-13).
 * Reutiliza los mismos endpoints que la pestaña Parámetros en Artículos.
 */
@Component({
  selector: 'app-planificacion',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './planificacion.html',
})
export class Planificacion implements OnInit {
  private readonly articulosService = inject(ArticulosService);

  readonly articulos = signal<ArticuloResponse[]>([]);
  readonly selectedId = signal<number | null>(null);
  readonly selectedArticulo = signal<ArticuloResponse | null>(null);
  readonly parametros = signal<ParametroPlanificacionResponse | null>(null);

  readonly loading = signal(false);
  readonly loadingParams = signal(false);
  readonly saving = signal(false);
  readonly editing = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);

  readonly politicasLote = POLITICAS_LOTE;

  formStockSeguridad = 0;
  formPuntoReorden = 0;
  formLoteMinimo = 1;
  formLoteMultiplo = 1;
  formPoliticaLote: PoliticaLote = 'LOTE_A_LOTE';

  ngOnInit(): void {
    this.cargarArticulos();
  }

  cargarArticulos(): void {
    this.loading.set(true);
    this.articulosService.getArticulos().subscribe({
      next: (data) => {
        this.articulos.set(data.filter((a) => a.activo));
        this.loading.set(false);
        if (data.length > 0 && !this.selectedId()) {
          this.seleccionar(data[0].id);
        }
      },
      error: (err) => {
        this.errorMessage.set(err.error?.message || 'No se pudo cargar artículos.');
        this.loading.set(false);
      },
    });
  }

  seleccionar(id: number | string): void {
    const numId = Number(id);
    this.selectedId.set(numId);
    this.editing.set(false);
    const art = this.articulos().find((a) => a.id === numId) ?? null;
    this.selectedArticulo.set(art);
    if (art) this.cargarParametros(art.id);
  }

  cargarParametros(id: number): void {
    this.loadingParams.set(true);
    this.parametros.set(null);
    this.articulosService.getParametrosPlanificacion(id).subscribe({
      next: (data) => {
        this.parametros.set(data);
        this.syncForm(data);
        this.loadingParams.set(false);
      },
      error: () => {
        this.parametros.set(null);
        this.loadingParams.set(false);
      },
    });
  }

  private syncForm(p: ParametroPlanificacionResponse): void {
    this.formStockSeguridad = Number(p.stockSeguridad ?? 0);
    this.formPuntoReorden = Number(p.puntoReorden ?? 0);
    this.formLoteMinimo = Number(p.loteMinimo ?? 1);
    this.formLoteMultiplo = Number(p.loteMultiplo ?? 1);
    this.formPoliticaLote = p.politicaLote ?? 'LOTE_A_LOTE';
  }

  iniciarEdicion(): void {
    const p = this.parametros();
    if (p) this.syncForm(p);
    this.editing.set(true);
  }

  cancelar(): void {
    this.editing.set(false);
    const p = this.parametros();
    if (p) this.syncForm(p);
  }

  guardar(): void {
    const id = this.selectedId();
    if (!id) return;

    if (this.formLoteMinimo <= 0 || this.formLoteMultiplo <= 0) {
      alert('Lote mínimo y lote múltiplo deben ser mayores a 0.');
      return;
    }

    const payload: UpdateParametroPlanificacionRequest = {
      stockSeguridad: Math.max(0, Number(this.formStockSeguridad)),
      puntoReorden: Math.max(0, Number(this.formPuntoReorden)),
      loteMinimo: Math.max(0.0001, Number(this.formLoteMinimo)),
      loteMultiplo: Math.max(0.0001, Number(this.formLoteMultiplo)),
      politicaLote: this.formPoliticaLote,
    };

    this.saving.set(true);
    this.articulosService.updateParametrosPlanificacion(id, payload).subscribe({
      next: (data) => {
        this.parametros.set(data);
        this.editing.set(false);
        this.saving.set(false);
        this.successMessage.set('Parámetros guardados.');
        setTimeout(() => this.successMessage.set(null), 3000);
      },
      error: (err) => {
        alert(err.error?.message || 'No se pudieron guardar los parámetros.');
        this.saving.set(false);
      },
    });
  }

  formatPolitica(politica: PoliticaLote | string | null | undefined): string {
    return this.politicasLote.find((p) => p.value === politica)?.label ?? politica ?? '—';
  }
}
