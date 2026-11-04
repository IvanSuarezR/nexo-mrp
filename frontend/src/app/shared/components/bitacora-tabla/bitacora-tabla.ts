import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, signal } from '@angular/core';
import { SkeletonModule } from 'primeng/skeleton';
import { RegistroBitacora, etiquetaOperacionBitacora } from '@shared/models/bitacora.models';

/** Clases de la pastilla de una operación según su tipo. */
export function claseOperacionBitacora(codigo: string | null): string {
  const valor = codigo ?? '';
  if (valor === 'ACCESO_DENEGADO' || valor === 'INICIO_SESION_FALLIDO' || valor === 'NO_AUTENTICADO') {
    return 'bg-rose-50 text-rose-700 border-rose-200';
  }
  if (valor.startsWith('INICIO_SESION') || valor === 'CIERRE_SESION') {
    return 'bg-indigo-50 text-indigo-700 border-indigo-200';
  }
  if (valor === 'ELIMINAR') {
    return 'bg-amber-50 text-amber-700 border-amber-200';
  }
  if (valor.endsWith('BITACORA') || valor === 'LECTURA_CAJA_NEGRA') {
    return 'bg-slate-50 text-slate-600 border-slate-200';
  }
  return 'bg-emerald-50 text-emerald-700 border-emerald-200';
}

/**
 * Registros de una bitácora: tabla en pantallas anchas y tarjetas en el celular. Al tocar un registro
 * se despliegan su detalle y su hash.
 */
@Component({
  selector: 'app-bitacora-tabla',
  standalone: true,
  imports: [DatePipe, SkeletonModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <!-- Celular: tarjetas -->
    <ul class="divide-y divide-line md:hidden">
      @if (cargando()) {
        @for (fila of [1, 2, 3]; track fila) {
          <li class="p-3"><p-skeleton height="3rem" /></li>
        }
      } @else {
        @for (r of registros(); track r.id) {
          <li>
            <button type="button" (click)="alternar(r.id)" [attr.aria-expanded]="expandido() === r.id"
              class="w-full space-y-1 p-3 text-left">
              <span class="flex items-center justify-between gap-2">
                <span [class]="'rounded-md border px-2 py-0.5 text-meta font-semibold ' + claseOperacion(r.operacion)">
                  {{ etiqueta(r.operacion) }}
                </span>
                <span class="rounded-md border px-2 py-0.5 text-meta font-semibold"
                  [class]="r.resultado < 400 ? 'border-emerald-200 bg-emerald-50 text-emerald-700' : 'border-rose-200 bg-rose-50 text-rose-700'">
                  {{ r.resultado }}
                </span>
              </span>
              <span class="block truncate text-meta font-semibold text-ink">{{ r.usuario || 'Sin sesión' }}</span>
              <span class="block truncate font-mono text-meta text-muted">{{ r.metodo }} {{ r.ruta }}</span>
              <span class="block font-mono text-meta text-muted">{{ r.fecha | date: 'dd/MM/yyyy HH:mm:ss' }} · {{ r.ip }}</span>
            </button>
            @if (expandido() === r.id) {
              <dl class="space-y-1 bg-subtle px-3 py-2 text-meta">
                <div><dt class="inline font-semibold text-muted">Registro:</dt> <dd class="ml-1 inline font-mono">#{{ r.id }}</dd></div>
                <div><dt class="inline font-semibold text-muted">Datos enviados:</dt> <dd class="ml-1 inline break-all font-mono">{{ r.datos || '—' }}</dd></div>
                <div><dt class="inline font-semibold text-muted">Hash:</dt> <dd class="ml-1 inline break-all font-mono text-muted">{{ r.hash }}</dd></div>
              </dl>
            }
          </li>
        } @empty {
          <li class="py-10 text-center text-meta text-muted">No hay registros para estos filtros.</li>
        }
      }
    </ul>

    <!-- Escritorio: tabla -->
    <div class="hidden overflow-x-auto md:block">
      <table class="w-full text-left text-meta">
        <thead class="bg-subtle text-meta uppercase tracking-wider text-muted">
          <tr>
            <th scope="col" class="w-24 px-3.5 py-2.5 2xl:w-40">Fecha y hora</th>
            <th scope="col" class="w-[30%] min-w-[130px] px-3.5 py-2.5">Usuario</th>
            <th scope="col" class="min-w-[120px] px-3.5 py-2.5">Operación</th>
            <th scope="col" class="w-[30%] min-w-[140px] px-3.5 py-2.5">Petición</th>
            <th scope="col" class="hidden min-w-[120px] px-3.5 py-2.5 2xl:table-cell">IP</th>
            <th scope="col" class="w-24 px-3.5 py-2.5 text-center">Resultado</th>
          </tr>
        </thead>
        <tbody class="divide-y divide-line">
          @if (cargando()) {
            @for (fila of [1, 2, 3, 4, 5]; track fila) {
              <tr><td class="px-3.5 py-2.5" colspan="6"><p-skeleton height="1rem" /></td></tr>
            }
          } @else {
            @for (r of registros(); track r.id) {
              <tr class="cursor-pointer hover:bg-subtle" tabindex="0" (click)="alternar(r.id)" (keydown.enter)="alternar(r.id)">
                <td class="px-3.5 py-2.5 font-mono text-meta text-ink">{{ r.fecha | date: 'dd/MM/yyyy HH:mm:ss' }}</td>
                <td class="max-w-0 px-3.5 py-2.5 text-ink">
                  <span class="block truncate" [title]="r.usuario || ''">{{ r.usuario || 'Sin sesión' }}</span>
                  <span class="block truncate font-mono text-muted 2xl:hidden" [title]="r.ip">{{ r.ip }}</span>
                </td>
                <td class="px-3.5 py-2.5">
                  <span [class]="'inline-block whitespace-nowrap rounded-md border px-2 py-0.5 text-meta font-semibold ' + claseOperacion(r.operacion)">
                    {{ etiqueta(r.operacion) }}
                  </span>
                </td>
                <td class="max-w-0 px-3.5 py-2.5 font-mono text-meta text-ink">
                  <span class="line-clamp-2 break-all" [title]="r.metodo + ' ' + r.ruta"><span class="font-semibold">{{ r.metodo }}</span> {{ r.ruta }}</span>
                </td>
                <td class="hidden break-all px-3.5 py-2.5 font-mono text-meta text-ink 2xl:table-cell">{{ r.ip }}</td>
                <td class="px-3.5 py-2.5 text-center">
                  <span class="rounded-md border px-2 py-0.5 text-meta font-semibold"
                    [class]="r.resultado < 400 ? 'border-emerald-200 bg-emerald-50 text-emerald-700' : 'border-rose-200 bg-rose-50 text-rose-700'">
                    {{ r.resultado }}
                  </span>
                </td>
              </tr>
              @if (expandido() === r.id) {
                <tr class="bg-subtle">
                  <td colspan="6" class="px-3.5 py-3">
                    <dl class="grid grid-cols-1 gap-x-6 gap-y-1.5 text-meta md:grid-cols-2">
                      <div><dt class="inline font-semibold text-muted">Registro:</dt> <dd class="ml-1 inline font-mono">#{{ r.id }}</dd></div>
                      <div><dt class="inline font-semibold text-muted">Usuario:</dt> <dd class="ml-1 inline break-all">{{ r.usuario || 'Sin sesión' }}</dd></div>
                      <div><dt class="inline font-semibold text-muted">IP:</dt> <dd class="ml-1 inline break-all font-mono">{{ r.ip }}</dd></div>
                      <div><dt class="inline font-semibold text-muted">Operación del sistema:</dt> <dd class="ml-1 inline font-mono">{{ r.accion || '—' }}</dd></div>
                      <div><dt class="inline font-semibold text-muted">Entidad:</dt> <dd class="ml-1 inline">{{ r.entidad || '—' }}{{ r.idEntidad ? ' #' + r.idEntidad : '' }}</dd></div>
                      <div><dt class="inline font-semibold text-muted">Equipo o navegador:</dt> <dd class="ml-1 inline">{{ r.agente || '—' }}</dd></div>
                      <div class="md:col-span-2"><dt class="inline font-semibold text-muted">Petición:</dt> <dd class="ml-1 inline break-all font-mono">{{ r.metodo }} {{ r.ruta }}</dd></div>
                      <div class="md:col-span-2"><dt class="inline font-semibold text-muted">Datos enviados:</dt> <dd class="ml-1 inline break-all font-mono">{{ r.datos || '—' }}</dd></div>
                      <div class="md:col-span-2"><dt class="inline font-semibold text-muted">Hash:</dt> <dd class="ml-1 inline break-all font-mono text-muted">{{ r.hash }}</dd></div>
                    </dl>
                  </td>
                </tr>
              }
            } @empty {
              <tr><td colspan="6" class="py-12 text-center text-muted">No hay registros para estos filtros.</td></tr>
            }
          }
        </tbody>
      </table>
    </div>
  `,
})
export class BitacoraTabla {
  readonly registros = input<RegistroBitacora[]>([]);
  readonly cargando = input(false);

  protected readonly expandido = signal<number | null>(null);
  protected readonly etiqueta = etiquetaOperacionBitacora;
  protected readonly claseOperacion = claseOperacionBitacora;

  protected alternar(id: number): void {
    this.expandido.set(this.expandido() === id ? null : id);
  }
}
