import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { SelectButtonModule } from 'primeng/selectbutton';
import {
  ArticuloResponse,
  ClasificacionAbc,
} from '../../../shared/models/articulo.models';
import { ArticulosService } from '../services/articulos.service';

@Component({
  selector: 'app-clase-abc-dialog',
  standalone: true,
  imports: [CommonModule, FormsModule, DialogModule, SelectButtonModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog
      [visible]="visible()"
      (visibleChange)="onVisibleChange($event)"
      [modal]="true"
      [dismissableMask]="true"
      [closeOnEscape]="true"
      [draggable]="false"
      [resizable]="false"
      [style]="{ width: '26rem', maxWidth: '95vw' }"
      header="Cambiar clase ABC">

      @if (articulo(); as art) {
        <div class="space-y-4 pt-1">
          
          <!-- Identificación del artículo -->
          <div class="p-3 bg-slate-50 border border-[#E2E8F0] rounded-xl flex items-center justify-between">
            <div class="min-w-0 pr-2">
              <span class="block text-xs font-mono font-bold text-[#0F172A] truncate">
                {{ art.codigo }}
              </span>
              <span class="block text-[11px] text-[#64748B] truncate">
                {{ art.descripcion }}
              </span>
            </div>
            <div class="shrink-0 text-right">
              <span class="text-[10px] text-slate-400 block uppercase font-semibold">Clase actual</span>
              <span class="font-bold text-xs text-[#0F172A] font-mono">
                {{ art.clasificacionAbc ?? 'Sin asignar' }}
              </span>
            </div>
          </div>

          <!-- Selector de Clase -->
          <div>
            <label class="block text-xs font-semibold text-[#0F172A] mb-2">
              Seleccionar nueva clase ABC
            </label>
            <div class="flex justify-center">
              <p-selectbutton
                [options]="opciones"
                [(ngModel)]="claseSeleccionada"
                optionLabel="label"
                optionValue="value"
                styleClass="w-full text-center"
              />
            </div>
          </div>

          <!-- Texto explicativo con alerta -->
          <div class="p-3 bg-amber-50 border border-amber-200 rounded-xl text-amber-900 text-xs flex gap-2.5 items-start">
            <i class="pi pi-info-circle text-amber-600 text-sm mt-0.5 shrink-0"></i>
            <p class="leading-relaxed">
              Al fijar la clase manualmente, el artículo queda protegido y no cambiará con el recálculo automático.
            </p>
          </div>

          <!-- Error si ocurre -->
          @if (errorMsg()) {
            <div class="p-2.5 bg-red-50 border border-red-200 text-red-700 rounded-lg text-xs">
              {{ errorMsg() }}
            </div>
          }

          <!-- Botones de Acción -->
          <div class="flex items-center justify-end gap-2 pt-3 border-t border-[#E2E8F0]">
            <button
              type="button"
              (click)="cerrar()"
              class="px-3.5 py-2 text-xs font-semibold text-[#64748B] hover:text-[#0F172A] hover:bg-slate-100 rounded-lg transition-colors cursor-pointer">
              Cancelar
            </button>
            <button
              type="button"
              (click)="guardar()"
              [disabled]="saving() || !claseSeleccionada"
              class="inline-flex items-center gap-1.5 px-4 py-2 bg-[#2563EB] hover:bg-[#1D4ED8] disabled:opacity-50 text-white rounded-lg text-xs font-semibold shadow-xs transition-all cursor-pointer">
              @if (saving()) {
                <i class="pi pi-spinner animate-spin text-xs"></i>
                <span>Guardando...</span>
              } @else {
                <span>Guardar</span>
              }
            </button>
          </div>

        </div>
      }

    </p-dialog>
  `,
})
export class ClaseAbcDialog {
  private readonly articulosService = inject(ArticulosService);
  private readonly messageService = inject(MessageService);

  readonly visible = input<boolean>(false);
  readonly articulo = input<ArticuloResponse | null>(null);

  readonly visibleChange = output<boolean>();
  readonly claseCambiada = output<ArticuloResponse>();

  readonly saving = signal<boolean>(false);
  readonly errorMsg = signal<string | null>(null);

  claseSeleccionada: ClasificacionAbc = 'A';

  readonly opciones = [
    { label: 'Clase A (80%)', value: 'A' },
    { label: 'Clase B (15%)', value: 'B' },
    { label: 'Clase C (5%)', value: 'C' },
  ];

  constructor() {
    effect(() => {
      const art = this.articulo();
      if (this.visible()) {
        this.errorMsg.set(null);
        this.saving.set(false);
        this.claseSeleccionada = art?.clasificacionAbc ?? 'A';
      }
    });
  }

  onVisibleChange(v: boolean): void {
    this.visibleChange.emit(v);
  }

  cerrar(): void {
    this.visibleChange.emit(false);
  }

  guardar(): void {
    const art = this.articulo();
    if (!art) return;

    this.saving.set(true);
    this.errorMsg.set(null);

    this.articulosService.updateClaseAbc(art.id, this.claseSeleccionada).subscribe({
      next: (resp) => {
        this.saving.set(false);
        this.messageService.add({
          severity: 'success',
          summary: 'Éxito',
          detail: 'Clase ABC actualizada',
        });
        this.claseCambiada.emit(resp);
        this.cerrar();
      },
      error: (err) => {
        this.saving.set(false);
        const msg = err.error?.message ?? err.error?.detail ?? 'No se pudo actualizar la clase ABC.';
        this.errorMsg.set(msg);
      },
    });
  }
}
