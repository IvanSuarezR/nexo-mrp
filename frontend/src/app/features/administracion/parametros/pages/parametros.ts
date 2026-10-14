import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { RouterModule } from '@angular/router';
import { AuthService } from '@core/auth/auth.service';
import {
  ConfiguracionResponse,
  UpdateConfiguracionRequest,
  VALORES_DEFECTO_CONFIGURACION,
} from '../models/configuracion.model';
import { ConfiguracionService } from '../services/configuracion.service';
import { BarraAccionesParametros } from '../components/barra-acciones-parametros/barra-acciones-parametros';
import { ConfiguracionGeneralCard } from '../components/configuracion-general-card/configuracion-general-card';
import { UltimaActualizacionCard } from '../components/ultima-actualizacion-card/ultima-actualizacion-card';
import { ValoresActualesCard } from '../components/valores-actuales-card/valores-actuales-card';

@Component({
  selector: 'app-parametros',
  standalone: true,
  imports: [
    CommonModule,
    RouterModule,
    ConfiguracionGeneralCard,
    ValoresActualesCard,
    UltimaActualizacionCard,
    BarraAccionesParametros,
  ],
  templateUrl: './parametros.html',
  styleUrl: './parametros.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Parametros implements OnInit {
  private readonly configuracionService = inject(ConfiguracionService);
  private readonly auth = inject(AuthService);

  readonly configuracion = signal<ConfiguracionResponse | null>(null);
  readonly isLoading = signal(true);
  readonly isSaving = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly toastMessage = signal<{ type: 'success' | 'error'; text: string } | null>(null);

  // Formulario en signals reactivas
  readonly formHorizonte = signal<number>(VALORES_DEFECTO_CONFIGURACION.horizonteSemanas);
  readonly formUnidadTiempo = signal<string>(VALORES_DEFECTO_CONFIGURACION.unidadTiempoDefecto);
  readonly formMoneda = signal<string>(VALORES_DEFECTO_CONFIGURACION.moneda);

  // Permisos: el rol de administrador gestiona parámetros (fuente: backend Spring Security)
  readonly canEdit = computed(() => this.auth.hasAnyRole(['ADMINISTRADOR']));

  // Validaciones con reglas del backend (@NotNull @Min(1))
  readonly errorHorizonte = computed<string | null>(() => {
    const val = this.formHorizonte();
    if (val === null || val === undefined || isNaN(val)) {
      return 'El horizonte de planificación es obligatorio.';
    }
    if (!Number.isInteger(val) || val < 1) {
      return 'El horizonte debe ser un número entero mayor o igual a 1 semana.';
    }
    if (val > 104) {
      return 'El horizonte máximo permitido no debe exceder 104 semanas (2 años).';
    }
    return null;
  });

  readonly isValid = computed(() => {
    return (
      this.errorHorizonte() === null &&
      Boolean(this.formUnidadTiempo() && this.formUnidadTiempo().trim()) &&
      Boolean(this.formMoneda() && this.formMoneda().trim())
    );
  });

  // Detección de cambios sin guardar
  readonly isDirty = computed(() => {
    const c = this.configuracion();
    if (!c) return false;
    return (
      c.horizonteSemanas !== this.formHorizonte() ||
      c.unidadTiempoDefecto !== this.formUnidadTiempo() ||
      c.moneda !== this.formMoneda()
    );
  });

  ngOnInit(): void {
    this.cargarConfiguracion();
  }

  cargarConfiguracion(): void {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    this.configuracionService.getConfiguracion().subscribe({
      next: (data) => {
        this.configuracion.set(data);
        this.formHorizonte.set(data.horizonteSemanas);
        this.formUnidadTiempo.set(data.unidadTiempoDefecto);
        this.formMoneda.set(data.moneda);
        this.isLoading.set(false);
      },
      error: (err) => {
        const msg =
          err?.error?.message ||
          (err?.status === 403
            ? 'No tiene permiso para consultar los parámetros del sistema.'
            : 'Error al conectar con el servidor.');
        this.errorMessage.set(msg);
        this.isLoading.set(false);
      },
    });
  }

  onHorizonteChange(nuevo: number): void {
    this.formHorizonte.set(nuevo);
  }

  onUnidadTiempoChange(nueva: string): void {
    this.formUnidadTiempo.set(nueva);
  }

  onMonedaChange(nueva: string): void {
    this.formMoneda.set(nueva);
  }

  restablecerValoresPorDefecto(): void {
    if (!this.canEdit()) return;
    this.formHorizonte.set(VALORES_DEFECTO_CONFIGURACION.horizonteSemanas);
    this.formUnidadTiempo.set(VALORES_DEFECTO_CONFIGURACION.unidadTiempoDefecto);
    this.formMoneda.set(VALORES_DEFECTO_CONFIGURACION.moneda);
    this.mostrarToast('success', 'Se cargaron los valores de fábrica en el formulario (sin guardar).');
  }

  cancelarCambios(): void {
    const c = this.configuracion();
    if (c) {
      this.formHorizonte.set(c.horizonteSemanas);
      this.formUnidadTiempo.set(c.unidadTiempoDefecto);
      this.formMoneda.set(c.moneda);
      this.mostrarToast('success', 'Cambios descartados. Se restauraron los valores guardados.');
    }
  }

  guardarConfiguracion(): void {
    if (!this.canEdit()) {
      this.mostrarToast('error', 'No cuenta con permisos para modificar la configuración.');
      return;
    }
    if (!this.isValid()) {
      this.mostrarToast('error', 'Por favor corrija los errores del formulario antes de guardar.');
      return;
    }

    const payload: UpdateConfiguracionRequest = {
      horizonteSemanas: Math.floor(this.formHorizonte()),
      unidadTiempoDefecto: this.formUnidadTiempo().trim(),
      moneda: this.formMoneda().trim(),
    };

    this.isSaving.set(true);

    this.configuracionService.updateConfiguracion(payload).subscribe({
      next: (guardado) => {
        this.configuracion.set(guardado);
        this.formHorizonte.set(guardado.horizonteSemanas);
        this.formUnidadTiempo.set(guardado.unidadTiempoDefecto);
        this.formMoneda.set(guardado.moneda);
        this.isSaving.set(false);
        this.mostrarToast('success', 'Parámetros del sistema guardados correctamente.');
      },
      error: (err) => {
        this.isSaving.set(false);
        const msg =
          err?.error?.message ||
          (err?.status === 403
            ? 'No tiene permisos suficientes para editar la configuración (PARAMETROS_SISTEMA_EDITAR requerido).'
            : 'No se pudieron guardar los parámetros del sistema.');
        this.mostrarToast('error', msg);
      },
    });
  }

  mostrarToast(type: 'success' | 'error', text: string): void {
    this.toastMessage.set({ type, text });
    setTimeout(() => {
      this.toastMessage.set(null);
    }, 4500);
  }
}
