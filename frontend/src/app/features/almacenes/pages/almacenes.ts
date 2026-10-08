import { CommonModule } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import {
  Almacen,
  CreateAlmacenRequest,
  UpdateAlmacenRequest,
} from '../../../shared/models/almacen.model';
import { AlmacenesService } from '../../../core/services/almacenes.service';

@Component({
  selector: 'app-almacenes',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './almacenes.html',
})
export class Almacenes implements OnInit {
  private readonly almacenesService = inject(AlmacenesService);

  // Estados reactivos principales (datos 100% reales del backend)
  readonly almacenes = signal<Almacen[]>([]);
  readonly selectedAlmacen = signal<Almacen | null>(null);
  readonly loading = signal<boolean>(false);
  readonly saving = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);

  // Filtros reactivos
  readonly searchTerm = signal<string>('');
  readonly filterEstado = signal<string>('');

  // Control del modal
  readonly showModal = signal<boolean>(false);
  readonly isEditing = signal<boolean>(false);
  readonly editingId = signal<number | null>(null);

  // Formulario alineado al contrato del backend (nombre y activo)
  formNombre = '';
  formActivo = true;

  // --- KPIs COMPUTADOS DESDE DATOS REALES ---
  readonly totalAlmacenes = computed(() => this.almacenes().length);
  readonly activos = computed(() => this.almacenes().filter((a) => a.activo).length);
  readonly inactivos = computed(() => this.almacenes().filter((a) => !a.activo).length);

  // Lista filtrada en tiempo real
  readonly almacenesFiltrados = computed(() => {
    const search = this.searchTerm().toLowerCase().trim();
    const estado = this.filterEstado();

    return this.almacenes().filter((a) => {
      const matchSearch =
        !search ||
        a.nombre.toLowerCase().includes(search) ||
        String(a.id).includes(search);

      const matchEstado =
        !estado ||
        (estado === 'ACTIVO' && a.activo) ||
        (estado === 'INACTIVO' && !a.activo);

      return matchSearch && matchEstado;
    });
  });

  ngOnInit(): void {
    this.cargarAlmacenes();
  }

  cargarAlmacenes(): void {
    this.loading.set(true);
    this.errorMessage.set(null);

    this.almacenesService.getAlmacenes().subscribe({
      next: (data) => {
        this.almacenes.set(data);

        // Mantener o seleccionar primer almacén
        const current = this.selectedAlmacen();
        if (current) {
          const match = data.find((x) => x.id === current.id);
          this.selectedAlmacen.set(match ?? (data.length > 0 ? data[0] : null));
        } else if (data.length > 0) {
          this.selectedAlmacen.set(data[0]);
        }

        this.loading.set(false);
      },
      error: (err) => {
        console.error('Error al cargar almacenes:', err);
        this.errorMessage.set('No se pudo conectar con el servicio de almacenes.');
        this.loading.set(false);
      },
    });
  }

  selectAlmacen(item: Almacen): void {
    this.selectedAlmacen.set(item);
  }

  closeDetalle(): void {
    this.selectedAlmacen.set(null);
  }

  limpiarFiltros(): void {
    this.searchTerm.set('');
    this.filterEstado.set('');
  }

  // --- GESTIÓN DEL FORMULARIO Y MODAL ---

  abrirModalCrear(): void {
    this.isEditing.set(false);
    this.editingId.set(null);
    this.formNombre = '';
    this.formActivo = true;
    this.showModal.set(true);
  }

  abrirModalEditar(alm: Almacen): void {
    this.isEditing.set(true);
    this.editingId.set(alm.id);
    this.formNombre = alm.nombre;
    this.formActivo = alm.activo;
    this.showModal.set(true);
  }

  cerrarModal(): void {
    this.showModal.set(false);
  }

  guardarAlmacen(): void {
    const nombre = this.formNombre.trim();
    if (!nombre) {
      alert('Por favor ingrese el nombre del almacén.');
      return;
    }

    this.saving.set(true);

    if (this.isEditing() && this.editingId()) {
      const payload: UpdateAlmacenRequest = {
        nombre,
        activo: this.formActivo,
      };

      this.almacenesService.updateAlmacen(this.editingId()!, payload).subscribe({
        next: (resp) => {
          this.saving.set(false);
          this.cerrarModal();
          this.selectedAlmacen.set(resp);
          this.cargarAlmacenes();
        },
        error: (err) => {
          console.error('Error al actualizar almacén:', err);
          alert('Error al actualizar almacén: ' + (err.error?.message || 'Error del servidor.'));
          this.saving.set(false);
        },
      });
    } else {
      const payload: CreateAlmacenRequest = {
        nombre,
      };

      this.almacenesService.createAlmacen(payload).subscribe({
        next: (resp) => {
          this.saving.set(false);
          this.cerrarModal();
          this.selectedAlmacen.set(resp);
          this.cargarAlmacenes();
        },
        error: (err) => {
          console.error('Error al registrar almacén:', err);
          alert('Error al crear almacén: ' + (err.error?.message || 'Verifique los datos e intente nuevamente.'));
          this.saving.set(false);
        },
      });
    }
  }

  toggleEstadoAlmacen(alm: Almacen): void {
    const nuevoEstado = !alm.activo;
    const accion = nuevoEstado ? 'activar' : 'desactivar';

    if (!confirm(`¿Está seguro de que desea ${accion} el almacén "${alm.nombre}"?`)) {
      return;
    }

    this.almacenesService.toggleEstadoAlmacen(alm.id, nuevoEstado, alm.nombre).subscribe({
      next: () => {
        const itemActualizado = { ...alm, activo: nuevoEstado };
        this.selectedAlmacen.set(itemActualizado);
        this.cargarAlmacenes();
      },
      error: (err) => {
        console.error('Error al cambiar estado del almacén:', err);
        alert('No se pudo cambiar el estado: ' + (err.error?.message || 'Error del servidor.'));
      },
    });
  }
}
