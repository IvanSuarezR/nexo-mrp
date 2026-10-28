import { CommonModule, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ConfirmationService, MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { InputNumberModule } from 'primeng/inputnumber';
import { SelectModule } from 'primeng/select';
import { TooltipModule } from 'primeng/tooltip';
import { ArticuloResponse } from '@shared/models/articulo.models';
import {
  ArticuloProveedorRequest,
  ArticuloProveedorResponse,
  ArticuloProveedorUpdateRequest,
  ProveedorResponse,
} from '../models/proveedor.models';
import { ProveedoresService } from '../services/proveedores.service';

@Component({
  selector: 'app-proveedor-articulos-dialog',
  standalone: true,
  imports: [
    CommonModule,
    DecimalPipe,
    ReactiveFormsModule,
    DialogModule,
    SelectModule,
    InputNumberModule,
    TooltipModule,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog
      [visible]="visible()"
      (visibleChange)="onVisibleChange($event)"
      [modal]="true"
      [dismissableMask]="false"
      [closeOnEscape]="true"
      [draggable]="false"
      [resizable]="false"
      [style]="{ width: '68rem', maxWidth: '96vw' }"
      styleClass="w-full max-w-5xl !rounded-2xl shadow-2xl"
      [header]="'Catálogo de Artículos Suministrados' + (proveedor() ? ' · ' + proveedor()!.razonSocial : '')">

      <div class="space-y-4 pt-1">

        <!-- Formulario de asociación / edición -->
        @if (canEditar()) {
          <form
            [formGroup]="form"
            (ngSubmit)="guardarAsociacion()"
            class="p-3 bg-slate-50 rounded-xl border border-[#E2E8F0] space-y-3">
            <div class="grid grid-cols-1 sm:grid-cols-12 gap-3 items-end">
              <div class="sm:col-span-5">
                <label for="ap-articulo" class="block text-xs font-semibold text-[#0F172A] mb-1">
                  Artículo <span class="text-red-500">*</span>
                </label>
                <p-select
                  inputId="ap-articulo"
                  [options]="articuloOpciones()"
                  formControlName="idArticulo"
                  optionLabel="label"
                  optionValue="value"
                  placeholder="Seleccionar artículo"
                  [filter]="true"
                  filterBy="label"
                  [showClear]="false"
                  styleClass="w-full !h-9 text-xs flex items-center"
                  size="small"
                />
                @if (isInvalid('idArticulo')) {
                  <p class="text-[11px] text-red-500 mt-1">Selecciona un artículo.</p>
                }
              </div>

              <div class="sm:col-span-3">
                <label for="ap-precio" class="block text-xs font-semibold text-[#0F172A] mb-1">Precio unitario</label>
                <p-inputnumber
                  inputId="ap-precio"
                  formControlName="precioUnitario"
                  [min]="0"
                  [minFractionDigits]="2"
                  [maxFractionDigits]="4"
                  mode="decimal"
                  placeholder="0.00"
                  styleClass="w-full !h-9 text-xs"
                  inputStyleClass="w-full h-9 px-3 bg-white border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] text-right focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB]"
                />
              </div>

              <div class="sm:col-span-2">
                <label for="ap-entrega" class="block text-xs font-semibold text-[#0F172A] mb-1">
                  Entrega <span class="text-red-500">*</span>
                </label>
                <p-inputnumber
                  inputId="ap-entrega"
                  formControlName="tiempoEntregaDias"
                  [min]="0"
                  suffix=" d"
                  placeholder="0"
                  styleClass="w-full !h-9 text-xs"
                  inputStyleClass="w-full h-9 px-3 bg-white border border-[#E2E8F0] rounded-lg text-xs font-mono text-[#0F172A] focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB]"
                />
                @if (isInvalid('tiempoEntregaDias')) {
                  <p class="text-[11px] text-red-500 mt-1">Requerido (≥ 0).</p>
                }
              </div>

              <div class="sm:col-span-2 flex items-center gap-2">
                <label class="inline-flex items-center gap-2 text-xs text-[#0F172A] cursor-pointer select-none">
                  <input type="checkbox" formControlName="esPredeterminado" class="w-4 h-4 rounded accent-[#2563EB]" />
                  <span>Predeterminado</span>
                </label>
              </div>
            </div>

            @if (asociacionError()) {
              <div class="text-[11px] text-red-600 flex items-center gap-1.5">
                <i class="pi pi-exclamation-triangle"></i>
                <span>{{ asociacionError() }}</span>
              </div>
            }

            <div class="flex items-center justify-end gap-2">
              @if (editandoId() !== null) {
                <button
                  type="button"
                  (click)="cancelarEdicion()"
                  class="px-3 py-1.5 text-xs font-semibold text-[#64748B] hover:text-[#0F172A] hover:bg-slate-100 rounded-lg transition-colors cursor-pointer">
                  Cancelar
                </button>
              }
              <button
                type="submit"
                [disabled]="form.invalid || guardandoAsociacion()"
                class="inline-flex items-center gap-1.5 px-3.5 py-1.5 bg-[#2563EB] hover:bg-[#1D4ED8] disabled:opacity-50 text-white rounded-lg text-xs font-semibold shadow-xs transition-all cursor-pointer">
                @if (guardandoAsociacion()) {
                  <i class="pi pi-spinner animate-spin text-xs"></i>
                } @else {
                  <i class="pi" [class.pi-plus]="editandoId() === null" [class.pi-check]="editandoId() !== null"></i>
                }
                <span>{{ editandoId() === null ? 'Agregar' : 'Guardar cambios' }}</span>
              </button>
            </div>
          </form>
        }

        <!-- Tabla de artículos asociados -->
        <div class="bg-white rounded-xl border border-[#E2E8F0] overflow-hidden">
          <div class="overflow-x-auto">
            <table class="w-full text-left border-collapse text-[0.8125rem] min-w-[640px]">
              <thead>
                <tr class="border-b border-[#E2E8F0] bg-[#F8FAFC] text-[0.6875rem] font-semibold text-[#64748B] uppercase tracking-wider">
                  <th class="py-2.5 px-3.5 min-w-[240px]">Artículo</th>
                  <th class="py-2.5 px-3.5 w-20 text-center">Unidad</th>
                  <th class="py-2.5 px-3.5 w-32 text-right">Precio</th>
                  <th class="py-2.5 px-3.5 w-28 text-right">Entrega</th>
                  <th class="py-2.5 px-3.5 w-32 text-center">Predeterminado</th>
                  <th class="py-2.5 px-3.5 w-24 text-center">Acciones</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @if (cargando()) {
                  @for (i of [1, 2, 3]; track i) {
                    <tr class="h-11">
                      <td colspan="6" class="py-2.5 px-3.5 text-xs text-slate-400">Cargando…</td>
                    </tr>
                  }
                } @else {
                  @for (a of articulos(); track a.id) {
                    <tr class="hover:bg-slate-50/80 transition-colors">
                      <td class="py-2.5 px-3.5">
                        <span class="font-mono text-xs font-semibold text-[#2563EB]">{{ a.codigoArticulo }}</span>
                        <span class="text-xs text-[#0F172A] ml-2">{{ a.descripcionArticulo }}</span>
                      </td>
                      <td class="py-2.5 px-3.5 text-center text-xs text-[#64748B]">{{ a.unidadMedida || '—' }}</td>
                      <td class="py-2.5 px-3.5 text-right text-xs font-mono text-[#0F172A]">
                        {{ a.precioUnitario !== null ? (a.precioUnitario | number:'1.2-4') : '—' }}
                      </td>
                      <td class="py-2.5 px-3.5 text-right text-xs font-mono text-[#0F172A]">
                        {{ a.tiempoEntregaDias !== null ? a.tiempoEntregaDias + ' d' : '—' }}
                      </td>
                      <td class="py-2.5 px-3.5 text-center">
                        @if (a.esPredeterminado) {
                          <span class="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
                            <i class="pi pi-star-fill text-[9px]"></i>
                            <span>Sí</span>
                          </span>
                        } @else {
                          <span class="text-xs text-slate-400">—</span>
                        }
                      </td>
                      <td class="py-2.5 px-3.5 text-center">
                        @if (canEditar()) {
                          <div class="flex items-center justify-center gap-1">
                            <button
                              type="button"
                              (click)="editarArticulo(a)"
                              pTooltip="Editar asociación"
                              tooltipPosition="top"
                              aria-label="Editar asociación"
                              class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-[#64748B] hover:text-[#2563EB] hover:bg-blue-50 transition cursor-pointer">
                              <i class="pi pi-pencil text-xs"></i>
                            </button>
                            <button
                              type="button"
                              (click)="quitarArticulo(a)"
                              pTooltip="Quitar artículo"
                              tooltipPosition="top"
                              aria-label="Quitar artículo"
                              class="w-7 h-7 inline-flex items-center justify-center rounded-lg text-slate-400 hover:text-red-600 hover:bg-red-50 transition cursor-pointer">
                              <i class="pi pi-trash text-xs"></i>
                            </button>
                          </div>
                        } @else {
                          <span class="text-xs text-slate-300">—</span>
                        }
                      </td>
                    </tr>
                  } @empty {
                    <tr>
                      <td colspan="6" class="py-10 text-center text-xs text-[#64748B]">
                        <i class="pi pi-box text-xl block mb-1 text-slate-300"></i>
                        Este proveedor aún no tiene artículos asociados.
                      </td>
                    </tr>
                  }
                }
              </tbody>
            </table>
          </div>
        </div>

        <div class="flex items-center justify-end pt-3 border-t border-[#E2E8F0]">
          <button
            type="button"
            (click)="cerrar()"
            class="px-3.5 py-2 text-xs font-semibold text-[#64748B] hover:text-[#0F172A] hover:bg-slate-100 rounded-lg transition-colors cursor-pointer">
            Cerrar
          </button>
        </div>

      </div>
    </p-dialog>
  `,
})
export class ProveedorArticulosDialog {
  private readonly proveedoresService = inject(ProveedoresService);
  private readonly messageService = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);

  readonly visible = input<boolean>(false);
  readonly proveedor = input<ProveedorResponse | null>(null);
  readonly canEditar = input<boolean>(false);

  readonly visibleChange = output<boolean>();

  readonly articulos = signal<ArticuloProveedorResponse[]>([]);
  readonly catalogoArticulos = signal<ArticuloResponse[]>([]);
  readonly cargando = signal<boolean>(false);
  readonly guardandoAsociacion = signal<boolean>(false);
  readonly asociacionError = signal<string | null>(null);
  readonly editandoId = signal<number | null>(null);

  readonly articuloOpciones = computed(() =>
    this.catalogoArticulos().map((a) => ({
      value: a.id,
      label: `${a.codigo} – ${a.descripcion}`,
    })),
  );

  readonly form = new FormGroup({
    idArticulo: new FormControl<number | null>(null, { validators: [Validators.required] }),
    precioUnitario: new FormControl<number | null>(null, { validators: [Validators.min(0)] }),
    tiempoEntregaDias: new FormControl<number | null>(null, {
      validators: [Validators.required, Validators.min(0)],
    }),
    esPredeterminado: new FormControl<boolean>(false, { nonNullable: true }),
  });

  constructor() {
    effect(() => {
      if (this.visible() && this.proveedor()) {
        this.cancelarEdicion();
        this.cargarAsociaciones();
        this.cargarCatalogo();
      }
    });
  }

  private cargarAsociaciones(): void {
    const p = this.proveedor();
    if (!p) return;
    this.cargando.set(true);
    this.proveedoresService.getArticulosDeProveedor(p.id).subscribe({
      next: (data) => {
        this.articulos.set(data ?? []);
        this.cargando.set(false);
      },
      error: () => {
        this.articulos.set([]);
        this.cargando.set(false);
      },
    });
  }

  private cargarCatalogo(): void {
    this.proveedoresService.getArticulos().subscribe({
      next: (data) => this.catalogoArticulos.set(data ?? []),
      error: () => this.catalogoArticulos.set([]),
    });
  }

  isInvalid(controlName: keyof typeof this.form.controls): boolean {
    const c = this.form.get(controlName);
    return Boolean(c && c.invalid && (c.dirty || c.touched));
  }

  editarArticulo(a: ArticuloProveedorResponse): void {
    this.editandoId.set(a.id);
    this.asociacionError.set(null);
    this.form.reset({
      idArticulo: a.idArticulo,
      precioUnitario: a.precioUnitario,
      tiempoEntregaDias: a.tiempoEntregaDias,
      esPredeterminado: a.esPredeterminado,
    });
    this.form.controls.idArticulo.disable();
  }

  cancelarEdicion(): void {
    this.editandoId.set(null);
    this.asociacionError.set(null);
    this.form.reset({
      idArticulo: null,
      precioUnitario: null,
      tiempoEntregaDias: null,
      esPredeterminado: false,
    });
    this.form.controls.idArticulo.enable();
  }

  guardarAsociacion(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const p = this.proveedor();
    if (!p) return;

    const raw = this.form.getRawValue();
    this.guardandoAsociacion.set(true);
    this.asociacionError.set(null);

    const idEditando = this.editandoId();
    if (idEditando !== null) {
      const req: ArticuloProveedorUpdateRequest = {
        precioUnitario: raw.precioUnitario,
        tiempoEntregaDias: raw.tiempoEntregaDias,
        esPredeterminado: raw.esPredeterminado,
      };
      this.proveedoresService.actualizarArticulo(p.id, idEditando, req).subscribe({
        next: () => {
          this.guardandoAsociacion.set(false);
          this.messageService.add({ severity: 'success', summary: 'Éxito', detail: 'Asociación actualizada' });
          this.cancelarEdicion();
          this.cargarAsociaciones();
        },
        error: (err) => this.handleAsociacionError(err),
      });
    } else {
      const req: ArticuloProveedorRequest = {
        idArticulo: raw.idArticulo!,
        precioUnitario: raw.precioUnitario,
        tiempoEntregaDias: raw.tiempoEntregaDias!,
        esPredeterminado: raw.esPredeterminado,
      };
      this.proveedoresService.asociarArticulo(p.id, req).subscribe({
        next: () => {
          this.guardandoAsociacion.set(false);
          this.messageService.add({ severity: 'success', summary: 'Éxito', detail: 'Artículo asociado' });
          this.cancelarEdicion();
          this.cargarAsociaciones();
        },
        error: (err) => this.handleAsociacionError(err),
      });
    }
  }

  quitarArticulo(a: ArticuloProveedorResponse): void {
    const p = this.proveedor();
    if (!p) return;

    this.confirmationService.confirm({
      header: 'Quitar artículo',
      message: `¿Quitar ${a.codigoArticulo} – ${a.descripcionArticulo} del proveedor?`,
      icon: 'pi pi-exclamation-triangle',
      acceptButtonProps: { label: 'Quitar', severity: 'danger' },
      rejectButtonProps: { label: 'Cancelar', severity: 'secondary', outlined: true },
      accept: () => {
        this.proveedoresService.quitarArticulo(p.id, a.id).subscribe({
          next: () => {
            this.messageService.add({ severity: 'success', summary: 'Artículo quitado', detail: a.codigoArticulo });
            this.articulos.update((list) => list.filter((x) => x.id !== a.id));
            if (this.editandoId() === a.id) {
              this.cancelarEdicion();
            }
          },
          error: (err) => {
            const msg = err.error?.message ?? err.error?.detail ?? 'No se pudo quitar el artículo.';
            this.messageService.add({ severity: 'error', summary: 'Error', detail: msg });
          },
        });
      },
    });
  }

  private handleAsociacionError(err: HttpErrorResponse): void {
    this.guardandoAsociacion.set(false);
    const msg =
      err.error?.message ?? err.error?.detail ?? 'No se pudo guardar la asociación.';
    this.asociacionError.set(msg);
    this.messageService.add({ severity: 'error', summary: 'Error', detail: msg });
  }

  onVisibleChange(v: boolean): void {
    this.visibleChange.emit(v);
  }

  cerrar(): void {
    this.visibleChange.emit(false);
  }
}
