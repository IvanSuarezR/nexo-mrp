import {
  ChangeDetectionStrategy,
  Component,
  input,
  output,
} from '@angular/core';
import { SkeletonModule } from 'primeng/skeleton';
import { TooltipModule } from 'primeng/tooltip';
import {
  CalendarioResponse,
  DiaCalendarioCell,
} from '../../models/calendario-fabrica.model';
import { DIAS_SEMANA_COMPLETO } from '../../utils/date-utils';

@Component({
  selector: 'app-calendario-grid',
  standalone: true,
  imports: [TooltipModule, SkeletonModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="bg-white rounded-xl border border-line shadow-xs overflow-hidden select-none">
      
      <!-- Encabezados de días de la semana (Lunes a Domingo) -->
      <div class="grid grid-cols-7 border-b border-line bg-subtle text-meta font-semibold text-muted uppercase tracking-wider text-center py-2.5">
        @for (nombreDia of encabezadosDias; track nombreDia) {
          <div class="px-1 truncate">
            <span class="hidden sm:inline">{{ nombreDia }}</span>
            <span class="sm:hidden">{{ nombreDia.slice(0, 3) }}</span>
          </div>
        }
      </div>

      <!-- Estado de carga con Skeleton -->
      @if (loading()) {
        <div class="grid grid-cols-7 gap-1 p-2 bg-slate-50/50">
          @for (i of skeletonItems; track i) {
            <div class="p-2 bg-white rounded-lg border border-slate-100 flex flex-col justify-between"
              [class.h-24]="vista() === 'mes'"
              [class.h-64]="vista() === 'semana'">
              <div class="flex justify-between items-center">
                <p-skeleton width="1.5rem" height="1.5rem" shape="circle" />
                <p-skeleton width="3rem" height="1rem" borderRadius="9999px" />
              </div>
              <p-skeleton width="80%" height="0.75rem" />
            </div>
          }
        </div>
      } @else {
        <!-- Grilla de Celdas -->
        <div class="grid grid-cols-7 gap-px bg-line p-px">
          @for (dia of dias(); track dia.fechaIso) {
            <div
              [tabindex]="dia.esDelMes ? 0 : -1"
              (keydown.enter)="onCeldaClick(dia)"
              (click)="onCeldaClick(dia)"
              [class.cursor-pointer]="dia.esDelMes && (dia.tieneExcepcion ? canEditar() : canCrear())"
              [class.bg-subtle]="!dia.esDelMes"
              [class.pointer-events-none]="!dia.esDelMes"
              [class.bg-slate-50]="!dia.esDelMes"
              [class.min-h-[85px]]="vista() === 'mes'"
              [class.sm:min-h-[105px]]="vista() === 'mes'"
              [class.min-h-[240px]]="vista() === 'semana'"
              [class.sm:min-h-[300px]]="vista() === 'semana'"
              [class.ring-2]="dia.esHoy"
              [class.ring-blue-500]="dia.esHoy"
              [class.ring-inset]="dia.esHoy"
              [class]="getCeldaClases(dia) + ' relative group p-1.5 sm:p-2 flex flex-col justify-between transition-colors outline-none focus-visible:ring-2 focus-visible:ring-brand'">
              
              <!-- Parte Superior: Número de día y Chip de Estado -->
              <div>
                <div class="flex flex-wrap items-center justify-between gap-1">
                  <!-- Número de día (Círculo azul si es hoy) -->
                  <span
                    class="w-6 h-6 rounded-full flex items-center justify-center text-xs font-semibold select-none shrink-0"
                    [class.bg-brand]="dia.esHoy"
                    [class.text-white]="dia.esHoy"
                    [class.text-ink]="!dia.esHoy && dia.esDelMes"
                    [class.text-muted]="!dia.esDelMes">
                    {{ dia.numeroDia }}
                  </span>

                  <!-- Chips de Estado si caben (desde 2xl); si no, el punto de la leyenda -->
                  @if (dia.esDelMes) {
                    <!-- Caso 1: Fin de semana descanso (sin excepción) -->
                    @if (dia.esFinDeSemana && !dia.tieneExcepcion) {
                      <span class="hidden 2xl:inline-block whitespace-nowrap text-meta font-semibold px-1.5 py-0.5 rounded bg-slate-200 text-muted">
                        Descanso
                      </span>
                      <span role="img" aria-label="Descanso" title="Descanso" class="2xl:hidden w-2 h-2 rounded-full bg-slate-400"></span>
                    }

                    <!-- Caso 2: Excepción NO laborable -->
                    @if (dia.tieneExcepcion && !dia.esLaborable) {
                      <span class="hidden 2xl:inline-block whitespace-nowrap text-meta font-semibold px-1.5 py-0.5 rounded bg-rose-100 text-danger">
                        No laborable
                      </span>
                      <span role="img" aria-label="No laborable" title="No laborable" class="2xl:hidden w-2 h-2 rounded-full bg-danger"></span>
                    }

                    <!-- Caso 3: Excepción Laborable especial -->
                    @if (dia.tieneExcepcion && dia.esLaborable) {
                      <span class="hidden 2xl:inline-block whitespace-nowrap text-meta font-semibold px-1.5 py-0.5 rounded bg-emerald-100 text-emerald-700">
                        Laborable esp.
                      </span>
                      <span role="img" aria-label="Laborable especial" title="Laborable especial" class="2xl:hidden w-2 h-2 rounded-full bg-emerald-500 ring-1 ring-emerald-300"></span>
                    }
                  }
                </div>

                <!-- Motivo / Descripción (si tiene excepción) -->
                @if (dia.esDelMes && dia.tieneExcepcion && dia.motivo) {
                  <p
                    class="hidden sm:block mt-1 text-meta font-medium leading-tight line-clamp-2 select-text"
                    [class.text-danger]="!dia.esLaborable"
                    [class.text-emerald-800]="dia.esLaborable"
                    [pTooltip]="dia.motivo"
                    tooltipPosition="top">
                    {{ dia.motivo }}
                  </p>
                }
              </div>

              <!-- Parte Inferior: Botones de Acción al Hover (Editar / Eliminar) -->
              @if (dia.esDelMes && dia.tieneExcepcion) {
                <div
                  class="flex items-center justify-end gap-1 pt-1 opacity-0 group-hover:opacity-100 group-focus-within:opacity-100 transition-opacity">
                  
                  @if (canEditar()) {
                    <button
                      type="button"
                      (click)="$event.stopPropagation(); onEditar.emit(dia.registro!)"
                      pTooltip="Editar día especial"
                      tooltipPosition="top"
                      aria-label="Editar"
                      class="w-6 h-6 rounded inline-flex items-center justify-center bg-white border border-line text-brand hover:bg-brand-soft transition cursor-pointer shadow-2xs">
                      <i class="pi pi-pencil text-meta"></i>
                    </button>
                  }

                  @if (canEliminar()) {
                    <button
                      type="button"
                      (click)="$event.stopPropagation(); onEliminar.emit(dia.registro!)"
                      pTooltip="Eliminar día especial"
                      tooltipPosition="top"
                      aria-label="Eliminar"
                      class="w-6 h-6 rounded inline-flex items-center justify-center bg-white border border-line text-rose-600 hover:bg-rose-50 transition cursor-pointer shadow-2xs">
                      <i class="pi pi-trash text-meta"></i>
                    </button>
                  }

                </div>
              }

            </div>
          }
        </div>
      }

    </div>
  `,
})
export class CalendarioGrid {
  readonly vista = input<'mes' | 'semana'>('mes');
  readonly dias = input.required<DiaCalendarioCell[]>();
  readonly loading = input<boolean>(false);
  readonly canCrear = input<boolean>(false);
  readonly canEditar = input<boolean>(false);
  readonly canEliminar = input<boolean>(false);

  readonly onDiaClick = output<DiaCalendarioCell>();
  readonly onEditar = output<CalendarioResponse>();
  readonly onEliminar = output<CalendarioResponse>();

  readonly encabezadosDias = DIAS_SEMANA_COMPLETO;
  readonly skeletonItems = Array.from({ length: 35 }, (_, i) => i);

  getCeldaClases(dia: DiaCalendarioCell): string {
    if (!dia.esDelMes) {
      return 'bg-slate-50/60';
    }

    if (dia.tieneExcepcion) {
      if (!dia.esLaborable) {
        // Excepción NO laborable: fondo rojo suave, borde superior rojo
        return 'bg-rose-50/60 border-t-2 border-t-danger hover:bg-rose-50';
      } else {
        // Excepción LABORABLE especial: fondo verde suave, borde superior verde
        return 'bg-emerald-50/60 border-t-2 border-t-emerald-500 hover:bg-emerald-50';
      }
    }

    if (dia.esFinDeSemana) {
      // Fin de semana normal: fondo gris suave
      return 'bg-slate-100/70 hover:bg-slate-100';
    }

    // Día laboral normal: fondo blanco
    return 'bg-white hover:bg-slate-50/80';
  }

  onCeldaClick(dia: DiaCalendarioCell): void {
    if (!dia.esDelMes) return;
    this.onDiaClick.emit(dia);
  }
}
