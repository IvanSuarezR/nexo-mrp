import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  input,
  output,
  signal,
} from '@angular/core';
import { SkeletonModule } from 'primeng/skeleton';
import { BlockError } from '../block-error/block-error';
import { Movimiento } from '@shared/models/movimiento.model';

interface DayPoint {
  date: Date;
  dateKey: string;
  label: string;
  showLabel: boolean;
  entradas: number;
  salidas: number;
  x: number;
  yEntradas: number;
  ySalidas: number;
}

@Component({
  selector: 'app-movimientos-chart',
  standalone: true,
  imports: [CommonModule, SkeletonModule, BlockError],
  template: `
    <div class="bg-white border border-line rounded-lg p-5 shadow-card flex flex-col justify-between h-full">
      <!-- Header de la tarjeta -->
      <div class="flex items-start justify-between gap-4 mb-4">
        <div>
          <h3 class="text-sm font-bold text-slate-900 tracking-tight">
            Movimientos de inventario por día
          </h3>
          <p class="text-xs text-muted mt-0.5">
            Últimos 20 días · Entradas vs. salidas
          </p>
        </div>
      </div>

      <!-- Contenido del Gráfico -->
      @if (loading()) {
        <div class="h-56 w-full flex items-end gap-2 px-4 pb-4">
          <p-skeleton height="6rem" styleClass="flex-1" />
          <p-skeleton height="9rem" styleClass="flex-1" />
          <p-skeleton height="5rem" styleClass="flex-1" />
          <p-skeleton height="11rem" styleClass="flex-1" />
          <p-skeleton height="8rem" styleClass="flex-1" />
        </div>
      } @else if (error()) {
        <div class="h-56 flex items-center">
          <app-block-error [message]="error()!" (retry)="retry.emit()" />
        </div>
      } @else {
        <div class="relative w-full overflow-hidden">
          <!-- Gráfico SVG fluido -->
          <svg
            viewBox="0 0 600 200"
            class="w-full h-52 overflow-visible select-none"
            preserveAspectRatio="none"
          >
            <defs>
              <!-- Gradiente Entradas (color de la empresa) -->
              <linearGradient id="gradEntradas" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stop-color="var(--color-brand)" stop-opacity="0.25" />
                <stop offset="100%" stop-color="var(--color-brand)" stop-opacity="0.0" />
              </linearGradient>

              <!-- Gradiente Salidas (ámbar) -->
              <linearGradient id="gradSalidas" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stop-color="#F59E0B" stop-opacity="0.2" />
                <stop offset="100%" stop-color="#F59E0B" stop-opacity="0.0" />
              </linearGradient>
            </defs>

            <!-- Líneas de cuadrícula horizontales -->
            <line x1="20" y1="30" x2="580" y2="30" stroke="var(--color-line)" stroke-width="1" stroke-dasharray="3 3" />
            <line x1="20" y1="80" x2="580" y2="80" stroke="var(--color-line)" stroke-width="1" stroke-dasharray="3 3" />
            <line x1="20" y1="130" x2="580" y2="130" stroke="var(--color-line)" stroke-width="1" stroke-dasharray="3 3" />
            <line x1="20" y1="170" x2="580" y2="170" stroke="var(--color-line)" stroke-width="1" />

            <!-- Área y Línea de Entradas -->
            @if (entradasAreaPath()) {
              <path [attr.d]="entradasAreaPath()" fill="url(#gradEntradas)" />
              <path
                [attr.d]="entradasLinePath()"
                fill="none"
                stroke="var(--color-brand)"
                stroke-width="2.5"
                stroke-linecap="round"
                stroke-linejoin="round"
              />
            }

            <!-- Área y Línea de Salidas -->
            @if (salidasAreaPath()) {
              <path [attr.d]="salidasAreaPath()" fill="url(#gradSalidas)" />
              <path
                [attr.d]="salidasLinePath()"
                fill="none"
                stroke="#F59E0B"
                stroke-width="2.5"
                stroke-linecap="round"
                stroke-linejoin="round"
              />
            }

            <!-- Puntos interactivos -->
            @for (pt of chartData().points; track pt.dateKey) {
              <!-- Punto Entradas -->
              <circle
                [attr.cx]="pt.x"
                [attr.cy]="pt.yEntradas"
                r="3.5"
                fill="var(--color-card)"
                stroke="var(--color-brand)"
                stroke-width="2"
                class="hover:r-5 transition-all cursor-pointer"
                (mouseenter)="activePoint.set({ point: pt, type: 'entradas' })"
                (mouseleave)="activePoint.set(null)"
              />

              <!-- Punto Salidas -->
              <circle
                [attr.cx]="pt.x"
                [attr.cy]="pt.ySalidas"
                r="3.5"
                fill="var(--color-card)"
                stroke="#F59E0B"
                stroke-width="2"
                class="hover:r-5 transition-all cursor-pointer"
                (mouseenter)="activePoint.set({ point: pt, type: 'salidas' })"
                (mouseleave)="activePoint.set(null)"
              />
            }
          </svg>

          <!-- Eje X: Etiquetas de fechas -->
          <div class="flex justify-between px-3 text-[10px] text-muted font-medium mt-2 select-none">
            @for (label of chartData().xLabels; track label.dateKey) {
              <span>{{ label.label }}</span>
            }
          </div>

          <!-- Tooltip flotante si hay hover -->
          @if (activePoint(); as active) {
            <div
              class="absolute top-2 right-4 bg-slate-900 text-white px-2.5 py-1.5 rounded-lg shadow-lg text-[11px] pointer-events-none z-10"
            >
              <span class="font-bold">{{ active.point.label }}:</span>
              <span class="ml-1 text-blue-300">Entradas: {{ active.point.entradas }}</span>
              <span class="ml-2 text-amber-300">Salidas: {{ active.point.salidas }}</span>
            </div>
          }
        </div>
      }

      <!-- Leyenda inferior -->
      <div class="flex items-center justify-center gap-6 pt-3 mt-2 border-t border-slate-100 text-xs text-slate-600 font-medium select-none">
        <div class="flex items-center gap-2">
          <span class="w-2.5 h-2.5 rounded-full bg-brand"></span>
          <span>Entradas de almacén</span>
        </div>
        <div class="flex items-center gap-2">
          <span class="w-2.5 h-2.5 rounded-full bg-[#F59E0B]"></span>
          <span>Salidas de almacén</span>
        </div>
      </div>
    </div>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MovimientosChart {
  readonly movimientos = input<Movimiento[]>([]);
  readonly loading = input<boolean>(false);
  readonly error = input<string | null>(null);
  readonly retry = output<void>();

  readonly activePoint = signal<{ point: DayPoint; type: string } | null>(null);

  /** Procesa los datos de los últimos 20 días */
  readonly chartData = computed(() => {
    const list = this.movimientos();
    const now = new Date();
    const points: DayPoint[] = [];

    // Mapear movimientos por fecha YYYY-MM-DD
    const mapEntradas = new Map<string, number>();
    const mapSalidas = new Map<string, number>();

    for (const m of list) {
      if (!m.fecha) continue;
      const key = m.fecha.substring(0, 10);
      const cant = Math.abs(Number(m.cantidad) || 0);
      if (m.tipo === 'ENTRADA' || m.tipo === 'AJUSTE_POSITIVO') {
        mapEntradas.set(key, (mapEntradas.get(key) ?? 0) + cant);
      } else if (m.tipo === 'SALIDA' || m.tipo === 'AJUSTE_NEGATIVO') {
        mapSalidas.set(key, (mapSalidas.get(key) ?? 0) + cant);
      }
    }

    // Generar últimos 20 días
    const months = [
      'ene', 'feb', 'mar', 'abr', 'may', 'jun',
      'jul', 'ago', 'sep', 'oct', 'nov', 'dic',
    ];

    let maxVal = 10;
    const rawDays: { date: Date; key: string; label: string; entradas: number; salidas: number }[] = [];

    for (let i = 19; i >= 0; i--) {
      const d = new Date(now.getTime() - i * 24 * 60 * 60 * 1000);
      const yyyy = d.getFullYear();
      const mm = String(d.getMonth() + 1).padStart(2, '0');
      const dd = String(d.getDate()).padStart(2, '0');
      const key = `${yyyy}-${mm}-${dd}`;
      const label = `${d.getDate()} ${months[d.getMonth()]}`;

      const ent = mapEntradas.get(key) ?? 0;
      const sal = mapSalidas.get(key) ?? 0;

      if (ent > maxVal) maxVal = ent;
      if (sal > maxVal) maxVal = sal;

      rawDays.push({ date: d, key, label, entradas: ent, salidas: sal });
    }

    const maxScale = Math.ceil(maxVal * 1.15);
    const svgWidth = 560;
    const startX = 20;
    const svgHeight = 140; // Rango de altura gráfica
    const bottomY = 170; // Nivel base 0

    const xLabels: { dateKey: string; label: string }[] = [];

    rawDays.forEach((rd, idx) => {
      const x = startX + (idx / 19) * svgWidth;
      const yEnt = bottomY - (rd.entradas / maxScale) * svgHeight;
      const ySal = bottomY - (rd.salidas / maxScale) * svgHeight;
      const showLabel = idx % 4 === 0 || idx === 19;

      if (showLabel) {
        xLabels.push({ dateKey: rd.key, label: rd.label });
      }

      points.push({
        date: rd.date,
        dateKey: rd.key,
        label: rd.label,
        showLabel,
        entradas: rd.entradas,
        salidas: rd.salidas,
        x,
        yEntradas: yEnt,
        ySalidas: ySal,
      });
    });

    return { points, maxScale, xLabels };
  });

  /** Genera path SVG para línea de Entradas */
  readonly entradasLinePath = computed(() => {
    const pts = this.chartData().points;
    if (pts.length === 0) return '';
    return pts.reduce((acc, p, i) => `${acc} ${i === 0 ? 'M' : 'L'} ${p.x} ${p.yEntradas}`, '');
  });

  /** Genera path SVG para área de Entradas */
  readonly entradasAreaPath = computed(() => {
    const pts = this.chartData().points;
    if (pts.length === 0) return '';
    const line = this.entradasLinePath();
    const last = pts[pts.length - 1];
    const first = pts[0];
    return `${line} L ${last.x} 170 L ${first.x} 170 Z`;
  });

  /** Genera path SVG para línea de Salidas */
  readonly salidasLinePath = computed(() => {
    const pts = this.chartData().points;
    if (pts.length === 0) return '';
    return pts.reduce((acc, p, i) => `${acc} ${i === 0 ? 'M' : 'L'} ${p.x} ${p.ySalidas}`, '');
  });

  /** Genera path SVG para área de Salidas */
  readonly salidasAreaPath = computed(() => {
    const pts = this.chartData().points;
    if (pts.length === 0) return '';
    const line = this.salidasLinePath();
    const last = pts[pts.length - 1];
    const first = pts[0];
    return `${line} L ${last.x} 170 L ${first.x} 170 Z`;
  });
}
