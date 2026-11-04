import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, computed, effect, inject, input, output, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { SelectModule } from 'primeng/select';
import { SaasApiService } from '../../data/saas-api.service';
import { CrearEmpresaRequest, PlanAdmin, RUBROS_EMPRESA, nombrePlan } from '../../data/saas.models';

const CLASE_CAMPO = 'h-9 w-full rounded-lg border bg-card px-3 text-sm text-ink outline-none focus:border-brand';

function vacia(): CrearEmpresaRequest {
  return {
    razonSocial: '', nit: '', tipoRubro: 'MANUFACTURA_GENERAL', ciudad: '', correoEmpresa: '', telefonoEmpresa: '',
    planId: null, periodicidad: 'MENSUAL', fechaFin: null,
    adminNombre: '', adminApellido: '', adminEmail: '', adminPassword: '', adminTelefono: '', motivo: '',
  };
}

/** Alta de una empresa con su Admin desde la consola, sin pasar por un pago. */
@Component({
  selector: 'app-nueva-empresa-dialog',
  standalone: true,
  imports: [FormsModule, DialogModule, SelectModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog [visible]="visible()" (visibleChange)="!$event && cerrar()" [modal]="true" [draggable]="false"
      [style]="{ width: '46rem', maxWidth: '95vw' }" header="Nueva empresa">
      <div class="space-y-4">
        <fieldset class="grid gap-3 sm:grid-cols-2">
          <legend class="mb-1 text-sm font-bold text-ink">Empresa</legend>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">Razón social
            <input aria-label="Razón social" type="text" maxlength="150" [(ngModel)]="f.razonSocial" (blur)="tocar('razonSocial')" [class]="clase('razonSocial')" />
            @if (falta('razonSocial')) { <span class="font-normal text-danger">Escribe la razón social.</span> }
          </label>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">NIT
            <input aria-label="NIT" type="text" maxlength="50" [(ngModel)]="f.nit" (blur)="tocar('nit')" [class]="clase('nit')" />
            @if (falta('nit')) { <span class="font-normal text-danger">Escribe el NIT.</span> }
          </label>
          <div class="flex flex-col gap-1 text-meta font-semibold text-ink">
            <label for="nueva-rubro">Rubro</label>
            <p-select inputId="nueva-rubro" [options]="rubros" optionLabel="label" optionValue="value" [(ngModel)]="f.tipoRubro" class="w-full" appendTo="body" />
          </div>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">Ciudad
            <input aria-label="Ciudad" type="text" maxlength="100" [(ngModel)]="f.ciudad" [class]="campo" />
          </label>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">Correo de la empresa
            <input aria-label="Correo de la empresa" type="email" maxlength="150" [(ngModel)]="f.correoEmpresa" [class]="campo" />
          </label>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">Teléfono
            <input aria-label="Teléfono" type="tel" maxlength="30" [(ngModel)]="f.telefonoEmpresa" [class]="campo" />
          </label>
        </fieldset>

        <fieldset class="grid gap-3 sm:grid-cols-3">
          <legend class="mb-1 text-sm font-bold text-ink">Suscripción</legend>
          <div class="flex flex-col gap-1 text-meta font-semibold text-ink">
            <label for="nueva-plan">Plan</label>
            <p-select inputId="nueva-plan" [options]="opcionesPlan()" optionLabel="etiqueta" optionValue="id" [(ngModel)]="f.planId" placeholder="Elige el plan" class="w-full" appendTo="body" />
            @if (intentado() && !f.planId) { <span class="font-normal text-danger">Elige el plan.</span> }
          </div>
          <div class="flex flex-col gap-1 text-meta font-semibold text-ink">
            <label for="nueva-periodicidad">Periodicidad</label>
            <p-select inputId="nueva-periodicidad" [options]="periodicidades" optionLabel="label" optionValue="value" [(ngModel)]="f.periodicidad" class="w-full" appendTo="body" />
          </div>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">Vence el
            <input aria-label="Vence el" type="date" [min]="hoy" [(ngModel)]="f.fechaFin" [class]="campo" />
            <span class="font-normal text-muted">Vacío: según la periodicidad. El plan gratuito no vence.</span>
          </label>
        </fieldset>

        <fieldset class="grid gap-3 sm:grid-cols-2">
          <legend class="mb-1 text-sm font-bold text-ink">Administrador de la empresa</legend>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">Nombre
            <input aria-label="Nombre" type="text" maxlength="100" [(ngModel)]="f.adminNombre" (blur)="tocar('adminNombre')" [class]="clase('adminNombre')" />
            @if (falta('adminNombre')) { <span class="font-normal text-danger">Escribe el nombre.</span> }
          </label>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">Apellido
            <input aria-label="Apellido" type="text" maxlength="100" [(ngModel)]="f.adminApellido" (blur)="tocar('adminApellido')" [class]="clase('adminApellido')" />
            @if (falta('adminApellido')) { <span class="font-normal text-danger">Escribe el apellido.</span> }
          </label>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">Correo
            <input aria-label="Correo" type="email" maxlength="150" autocomplete="off" [(ngModel)]="f.adminEmail" (blur)="tocar('adminEmail')" [class]="clase('adminEmail')" />
            @if (falta('adminEmail')) { <span class="font-normal text-danger">Escribe el correo: con él entrará.</span> }
          </label>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">Contraseña inicial
            <input aria-label="Contraseña inicial" type="password" maxlength="100" autocomplete="new-password" [(ngModel)]="f.adminPassword" (blur)="tocar('adminPassword')" [class]="clase('adminPassword', f.adminPassword.length < 8)" />
            @if (falta('adminPassword', f.adminPassword.length < 8)) { <span class="font-normal text-danger">Debe tener al menos 8 caracteres.</span> }
          </label>
        </fieldset>

        <label class="flex flex-col gap-1 text-meta font-semibold text-ink">Motivo
          <input aria-label="Motivo" type="text" maxlength="300" placeholder="Ej.: Cliente atendido en persona" [(ngModel)]="f.motivo" (blur)="tocar('motivo')" [class]="clase('motivo')" />
          @if (falta('motivo')) { <span class="font-normal text-danger">Escribe el motivo: queda en el historial.</span> }
        </label>
      </div>
      <ng-template #footer>
        <button type="button" (click)="cerrar()" [disabled]="guardando()"
          class="h-9 rounded-lg border border-line bg-card px-3.5 text-meta font-semibold text-ink hover:bg-subtle">Cancelar</button>
        <button type="button" (click)="crear()" [disabled]="guardando()"
          class="h-9 rounded-lg bg-brand px-3.5 text-meta font-semibold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong disabled:opacity-50">
          {{ guardando() ? 'Creando…' : 'Crear empresa' }}
        </button>
      </ng-template>
    </p-dialog>
  `,
})
export class NuevaEmpresaDialog {
  private readonly api = inject(SaasApiService);
  private readonly mensajes = inject(MessageService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly visible = input(false);
  readonly cerrado = output<void>();

  protected f = vacia();
  protected readonly campo = CLASE_CAMPO + ' border-line';
  protected readonly rubros = RUBROS_EMPRESA;
  protected readonly periodicidades = [
    { value: 'MENSUAL', label: 'Mensual' },
    { value: 'ANUAL', label: 'Anual' },
  ];
  protected readonly hoy = new Date().toISOString().slice(0, 10);
  protected readonly guardando = signal(false);
  protected readonly intentado = signal(false);
  private readonly tocados = signal<ReadonlySet<string>>(new Set());
  private readonly planes = signal<PlanAdmin[]>([]);
  protected readonly opcionesPlan = computed(() =>
    this.planes().map((p) => ({
      id: p.id,
      etiqueta: nombrePlan(p.nombre) + (p.precioMensual > 0 ? ` · USD ${p.precioMensual}/mes` : ' · sin costo'),
    })),
  );

  constructor() {
    // Los planes se piden al abrir: el diálogo vive en la consola, que casi nunca crea empresas.
    effect(() => {
      if (this.visible()) {
        this.api.getPlanesAdmin().pipe(takeUntilDestroyed(this.destroyRef)).subscribe((p) => this.planes.set(p));
      }
    });
  }

  protected tocar(campo: string): void {
    this.tocados.update((t) => new Set(t).add(campo));
  }

  protected falta(campo: keyof CrearEmpresaRequest, invalido = false): boolean {
    const vacio = !String(this.f[campo] ?? '').trim();
    return (this.intentado() || this.tocados().has(campo)) && (vacio || invalido);
  }

  protected clase(campo: keyof CrearEmpresaRequest, invalido = false): string {
    return CLASE_CAMPO + (this.falta(campo, invalido) ? ' border-danger' : ' border-line');
  }

  protected cerrar(): void {
    if (this.guardando()) return;
    this.f = vacia();
    this.intentado.set(false);
    this.tocados.set(new Set());
    this.cerrado.emit();
  }

  protected crear(): void {
    this.intentado.set(true);
    const f = this.f;
    const requeridos = [f.razonSocial, f.nit, f.adminNombre, f.adminApellido, f.adminEmail, f.motivo];
    if (requeridos.some((v) => !v.trim()) || !f.planId || f.adminPassword.length < 8) return;
    this.guardando.set(true);
    this.api
      .crearEmpresa({ ...f, fechaFin: f.fechaFin || null })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (detalle) => {
          this.guardando.set(false);
          this.mensajes.add({ severity: 'success', summary: 'Empresa creada', detail: detalle.resumen.razonSocial });
          this.cerrar();
          void this.router.navigate(['/saas-admin/empresas', detalle.resumen.idEmpresa]);
        },
        error: (err: HttpErrorResponse) => {
          this.guardando.set(false);
          this.mensajes.add({ severity: 'error', summary: 'No se pudo crear la empresa', detail: err.error?.message ?? 'Revisa los datos e inténtalo de nuevo.' });
        },
      });
  }
}
