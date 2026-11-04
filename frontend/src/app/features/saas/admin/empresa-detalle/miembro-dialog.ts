import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, effect, inject, input, output, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { rolLabel } from '@core/permissions/role.model';
import { SaasApiService } from '../../data/saas-api.service';
import { MiembroEmpresaDto, RolEmpresa } from '../../data/saas.models';

const CLASE_CAMPO = 'h-9 w-full rounded-lg border bg-card px-3 text-sm text-ink outline-none focus:border-brand';

/** Crear o editar una cuenta de una empresa desde la consola. Sin miembro, es una cuenta nueva. */
@Component({
  selector: 'app-miembro-dialog',
  standalone: true,
  imports: [FormsModule, DialogModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog [visible]="visible()" (visibleChange)="!$event && cerrar()" [modal]="true" [draggable]="false"
      [style]="{ width: '34rem', maxWidth: '95vw' }" [header]="miembro() ? 'Editar a ' + miembro()!.nombre : 'Nuevo miembro'">
      <div class="space-y-3">
        <div class="grid gap-3 sm:grid-cols-2">
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">Nombre
            <input aria-label="Nombre" type="text" maxlength="100" [(ngModel)]="nombre" (blur)="tocar('nombre')" [class]="clase('nombre', !nombre.trim())" />
            @if (mostrar('nombre', !nombre.trim())) { <span class="font-normal text-danger">Escribe el nombre.</span> }
          </label>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">Apellido
            <input aria-label="Apellido" type="text" maxlength="100" [(ngModel)]="apellido" (blur)="tocar('apellido')" [class]="clase('apellido', !apellido.trim())" />
            @if (mostrar('apellido', !apellido.trim())) { <span class="font-normal text-danger">Escribe el apellido.</span> }
          </label>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">Correo
            <input aria-label="Correo" type="email" maxlength="150" autocomplete="off" [(ngModel)]="email" (blur)="tocar('email')" [class]="clase('email', !email.trim())" />
            @if (mostrar('email', !email.trim())) { <span class="font-normal text-danger">Escribe el correo: con él entrará.</span> }
          </label>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink">Teléfono
            <input aria-label="Teléfono" type="tel" maxlength="30" [(ngModel)]="telefono" [class]="clase('telefono', false)" />
          </label>
          <label class="flex flex-col gap-1 text-meta font-semibold text-ink sm:col-span-2">
            {{ miembro() ? 'Contraseña nueva' : 'Contraseña inicial' }}
            <input type="password" [attr.aria-label]="miembro() ? 'Contraseña nueva' : 'Contraseña inicial'" maxlength="100" autocomplete="new-password" [(ngModel)]="clave" (blur)="tocar('clave')" [class]="clase('clave', claveInvalida())" />
            @if (mostrar('clave', claveInvalida())) {
              <span class="font-normal text-danger">Debe tener al menos 8 caracteres.</span>
            } @else if (miembro()) {
              <span class="font-normal text-muted">Déjala vacía para no cambiarla.</span>
            }
          </label>
        </div>
        <fieldset>
          <legend class="text-meta font-semibold text-ink">Roles</legend>
          <div class="mt-1 grid gap-2 sm:grid-cols-2">
            @for (r of roles(); track r.id) {
              <label class="flex cursor-pointer items-center gap-2 rounded-lg border p-2 text-meta text-ink"
                [class]="elegidos().has(r.id) ? 'border-brand bg-brand-soft' : 'border-line hover:bg-subtle'">
                <input type="checkbox" class="h-4 w-4" [checked]="elegidos().has(r.id)" (change)="alternar(r.id)" />
                <span class="font-semibold">{{ rol(r.nombre) }}</span>
                @if (r.propio) { <span class="text-muted">· propio</span> }
              </label>
            }
          </div>
          @if (intentado() && elegidos().size === 0) {
            <p class="mt-1 text-meta text-danger">Elige al menos un rol.</p>
          }
        </fieldset>
      </div>
      <ng-template #footer>
        <button type="button" (click)="cerrar()" [disabled]="guardando()"
          class="h-9 rounded-lg border border-line bg-card px-3.5 text-meta font-semibold text-ink hover:bg-subtle">Cancelar</button>
        <button type="button" (click)="guardar()" [disabled]="guardando()"
          class="h-9 rounded-lg bg-brand px-3.5 text-meta font-semibold text-[var(--tenant-primary-contrast)] hover:bg-brand-strong disabled:opacity-50">
          {{ guardando() ? 'Guardando…' : miembro() ? 'Guardar cambios' : 'Crear miembro' }}
        </button>
      </ng-template>
    </p-dialog>
  `,
})
export class MiembroDialog {
  private readonly api = inject(SaasApiService);
  private readonly mensajes = inject(MessageService);
  private readonly destroyRef = inject(DestroyRef);

  readonly idEmpresa = input.required<number>();
  readonly visible = input(false);
  readonly miembro = input<MiembroEmpresaDto | null>(null);
  readonly cerrado = output<void>();
  readonly guardado = output<void>();

  protected nombre = '';
  protected apellido = '';
  protected email = '';
  protected telefono = '';
  protected clave = '';
  protected readonly rol = rolLabel;
  protected readonly roles = signal<RolEmpresa[]>([]);
  protected readonly elegidos = signal<ReadonlySet<number>>(new Set());
  protected readonly guardando = signal(false);
  protected readonly intentado = signal(false);
  private readonly tocados = signal<ReadonlySet<string>>(new Set());

  constructor() {
    effect(() => {
      if (this.visible()) this.preparar();
    });
  }

  private preparar(): void {
    const m = this.miembro();
    this.nombre = m?.nombre ?? '';
    this.apellido = m?.apellido ?? '';
    this.email = m?.email ?? '';
    this.telefono = m?.telefono ?? '';
    this.clave = '';
    this.intentado.set(false);
    this.tocados.set(new Set());
    this.elegidos.set(new Set());
    this.api
      .getRolesEmpresa(this.idEmpresa())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((roles) => {
        this.roles.set(roles);
        this.elegidos.set(new Set(roles.filter((r) => m?.roles.includes(r.nombre)).map((r) => r.id)));
      });
  }

  protected claveInvalida(): boolean {
    return this.miembro() ? this.clave.length > 0 && this.clave.length < 8 : this.clave.length < 8;
  }

  protected tocar(campo: string): void {
    this.tocados.update((t) => new Set(t).add(campo));
  }

  protected mostrar(campo: string, invalido: boolean): boolean {
    return invalido && (this.intentado() || this.tocados().has(campo));
  }

  protected clase(campo: string, invalido: boolean): string {
    return CLASE_CAMPO + (this.mostrar(campo, invalido) ? ' border-danger' : ' border-line');
  }

  protected alternar(id: number): void {
    const nuevos = new Set(this.elegidos());
    if (!nuevos.delete(id)) nuevos.add(id);
    this.elegidos.set(nuevos);
  }

  protected cerrar(): void {
    if (!this.guardando()) this.cerrado.emit();
  }

  protected guardar(): void {
    this.intentado.set(true);
    if (!this.nombre.trim() || !this.apellido.trim() || !this.email.trim() || this.claveInvalida() || this.elegidos().size === 0) return;
    const miembro = this.miembro();
    const clave = this.clave || null;
    const datos = {
      nombre: this.nombre.trim(),
      apellido: this.apellido.trim(),
      email: this.email.trim(),
      telefono: this.telefono.trim() || null,
      password: clave,
      passwordConfirmation: clave,
      rolIds: [...this.elegidos()],
    };
    this.guardando.set(true);
    (miembro
      ? this.api.actualizarMiembro(this.idEmpresa(), miembro.id, datos)
      : this.api.crearMiembro(this.idEmpresa(), datos)
    )
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.guardando.set(false);
          this.mensajes.add({ severity: 'success', summary: miembro ? 'Cuenta actualizada' : 'Miembro creado', detail: datos.email });
          this.guardado.emit();
        },
        error: (err: HttpErrorResponse) => {
          this.guardando.set(false);
          this.mensajes.add({ severity: 'error', summary: 'No se pudo guardar', detail: err.error?.message ?? err.error?.detail ?? 'Revisa los datos e inténtalo de nuevo.' });
        },
      });
  }
}
