import { CommonModule } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import {
  CalendarioResponse,
  ConfiguracionResponse,
  CreateCalendarioRequest,
  UpdateCalendarioRequest,
  UpdateConfiguracionRequest,
} from './models/configuracion.model';
import { ConfiguracionService } from './services/configuracion.service';

@Component({
  selector: 'app-parametros',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './parametros.html',
})
export class Parametros implements OnInit {
  private readonly configuracionService = inject(ConfiguracionService);

  readonly activeSection = signal<'config' | 'calendario'>('config');

  readonly configuracion = signal<ConfiguracionResponse | null>(null);
  readonly loadingConfig = signal(false);
  readonly savingConfig = signal(false);
  readonly editingConfig = signal(false);

  formHorizonte = 12;
  formUnidadTiempo = 'SEMANA';
  formMoneda = 'BOB';

  readonly calendario = signal<CalendarioResponse[]>([]);
  readonly loadingCal = signal(false);
  readonly savingCal = signal(false);
  readonly showCalModal = signal(false);
  readonly isEditingCal = signal(false);
  readonly editingCalId = signal<number | null>(null);

  formFecha = '';
  formEsLaborable = false;
  formMotivo = '';

  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);

  ngOnInit(): void {
    this.cargarConfiguracion();
    this.cargarCalendario();
  }

  flashSuccess(msg: string): void {
    this.successMessage.set(msg);
    setTimeout(() => this.successMessage.set(null), 3500);
  }

  setSection(section: 'config' | 'calendario'): void {
    this.activeSection.set(section);
  }

  cargarConfiguracion(): void {
    this.loadingConfig.set(true);
    this.errorMessage.set(null);
    this.configuracionService.getConfiguracion().subscribe({
      next: (data) => {
        this.configuracion.set(data);
        this.formHorizonte = data.horizonteSemanas;
        this.formUnidadTiempo = data.unidadTiempoDefecto;
        this.formMoneda = data.moneda;
        this.loadingConfig.set(false);
      },
      error: (err) => {
        this.errorMessage.set(err.error?.message || 'No se pudo cargar la configuración.');
        this.loadingConfig.set(false);
      },
    });
  }

  iniciarEdicionConfig(): void {
    const c = this.configuracion();
    if (c) {
      this.formHorizonte = c.horizonteSemanas;
      this.formUnidadTiempo = c.unidadTiempoDefecto;
      this.formMoneda = c.moneda;
    }
    this.editingConfig.set(true);
  }

  cancelarEdicionConfig(): void {
    this.editingConfig.set(false);
    const c = this.configuracion();
    if (c) {
      this.formHorizonte = c.horizonteSemanas;
      this.formUnidadTiempo = c.unidadTiempoDefecto;
      this.formMoneda = c.moneda;
    }
  }

  guardarConfiguracion(): void {
    if (this.formHorizonte < 1) {
      alert('El horizonte en semanas debe ser al menos 1.');
      return;
    }
    if (!this.formUnidadTiempo.trim() || !this.formMoneda.trim()) {
      alert('Unidad de tiempo y moneda son obligatorios.');
      return;
    }

    const payload: UpdateConfiguracionRequest = {
      horizonteSemanas: Number(this.formHorizonte),
      unidadTiempoDefecto: this.formUnidadTiempo.trim(),
      moneda: this.formMoneda.trim().toUpperCase(),
    };

    this.savingConfig.set(true);
    this.configuracionService.updateConfiguracion(payload).subscribe({
      next: (data) => {
        this.configuracion.set(data);
        this.editingConfig.set(false);
        this.savingConfig.set(false);
        this.flashSuccess('Configuración guardada.');
      },
      error: (err) => {
        alert(err.error?.message || 'No se pudo guardar la configuración.');
        this.savingConfig.set(false);
      },
    });
  }

  cargarCalendario(): void {
    this.loadingCal.set(true);
    this.configuracionService.getCalendario().subscribe({
      next: (data) => {
        this.calendario.set(data ?? []);
        this.loadingCal.set(false);
      },
      error: (err) => {
        this.errorMessage.set(err.error?.message || 'No se pudo cargar el calendario.');
        this.loadingCal.set(false);
      },
    });
  }

  abrirCrearCal(): void {
    this.isEditingCal.set(false);
    this.editingCalId.set(null);
    this.formFecha = new Date().toISOString().substring(0, 10);
    this.formEsLaborable = false;
    this.formMotivo = '';
    this.showCalModal.set(true);
  }

  abrirEditarCal(item: CalendarioResponse): void {
    this.isEditingCal.set(true);
    this.editingCalId.set(item.id);
    this.formFecha = item.fecha;
    this.formEsLaborable = item.esLaborable;
    this.formMotivo = item.motivoNoLaborable ?? '';
    this.showCalModal.set(true);
  }

  cerrarCalModal(): void {
    this.showCalModal.set(false);
  }

  guardarCalendario(): void {
    if (!this.isEditingCal() && !this.formFecha) {
      alert('La fecha es obligatoria.');
      return;
    }

    this.savingCal.set(true);

    if (this.isEditingCal() && this.editingCalId()) {
      const payload: UpdateCalendarioRequest = {
        esLaborable: this.formEsLaborable,
        motivoNoLaborable: this.formEsLaborable ? null : this.formMotivo.trim() || null,
      };

      this.configuracionService.updateCalendario(this.editingCalId()!, payload).subscribe({
        next: () => {
          this.savingCal.set(false);
          this.cerrarCalModal();
          this.flashSuccess('Día de calendario actualizado.');
          this.cargarCalendario();
        },
        error: (err) => {
          alert(err.error?.message || 'No se pudo actualizar el día.');
          this.savingCal.set(false);
        },
      });
      return;
    }

    const createPayload: CreateCalendarioRequest = {
      fecha: this.formFecha,
      esLaborable: this.formEsLaborable,
      motivoNoLaborable: this.formEsLaborable ? null : this.formMotivo.trim() || null,
    };

    this.configuracionService.createCalendario(createPayload).subscribe({
      next: () => {
        this.savingCal.set(false);
        this.cerrarCalModal();
        this.flashSuccess('Día de calendario registrado.');
        this.cargarCalendario();
      },
      error: (err) => {
        alert(err.error?.message || 'No se pudo crear el registro de calendario.');
        this.savingCal.set(false);
      },
    });
  }

  eliminarCalendario(item: CalendarioResponse): void {
    if (!confirm(`¿Eliminar el registro del ${item.fecha}?`)) return;

    this.configuracionService.deleteCalendario(item.id).subscribe({
      next: () => {
        this.flashSuccess('Registro eliminado.');
        this.cargarCalendario();
      },
      error: (err) => {
        alert(err.error?.message || 'No se pudo eliminar el registro.');
      },
    });
  }
}
