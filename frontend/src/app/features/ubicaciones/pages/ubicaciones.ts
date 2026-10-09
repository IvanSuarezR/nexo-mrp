import { CommonModule } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { Almacen } from '../../../shared/models/almacen.model';
import {
  UbicacionResponse,
} from '../models/ubicacion.model';
import { AlmacenesService } from '../../almacenes/services/almacenes.service';
import { UbicacionesService } from '../services/ubicaciones.service';

@Component({
  selector: 'app-ubicaciones',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './ubicaciones.html',
})
export class Ubicaciones implements OnInit {
  private readonly almacenesService = inject(AlmacenesService);
  private readonly ubicacionesService = inject(UbicacionesService);

  // --- ESTADO PRINCIPAL ---
  readonly almacenes = signal<Almacen[]>([]);
  readonly selectedAlmacenId = signal<number | null>(null);
  readonly ubicaciones = signal<UbicacionResponse[]>([]);

  readonly loading = signal<boolean>(false);
  readonly saving = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);

  // --- FILTROS Y ORDEN ---
  readonly searchTerm = signal<string>('');
  readonly sortField = signal<'nombre' | 'nombreAlmacen'>('nombre');
  readonly sortAsc = signal<boolean>(true);

  // --- PAGINACIÓN ---
  readonly currentPage = signal<number>(1);
  readonly pageSize = signal<number>(10);

  // --- MODALES ---
  readonly showModal = signal<boolean>(false);
  readonly isEditing = signal<boolean>(false);
  readonly editingId = signal<number | null>(null);
  readonly showDeleteConfirm = signal<boolean>(false);
  readonly deletingId = signal<number | null>(null);
  readonly deletingNombre = signal<string>('');

  // --- FORMULARIO ---
  formNombre = '';

  // --- COMPUTED SIGNALS ---

  readonly selectedAlmacen = computed(() => {
    const id = this.selectedAlmacenId();
    if (!id) return null;
    return this.almacenes().find((a) => a.id === id) ?? null;
  });

  readonly ubicacionesFiltradas = computed(() => {
    const term = this.searchTerm().toLowerCase().trim();
    let lista = this.ubicaciones();

    if (term) {
      lista = lista.filter(
        (u) =>
          u.nombre.toLowerCase().includes(term) ||
          u.nombreAlmacen?.toLowerCase().includes(term)
      );
    }

    // Ordenamiento
    const field = this.sortField();
    const asc = this.sortAsc();
    lista = [...lista].sort((a, b) => {
      const va = (a[field] ?? '').toLowerCase();
      const vb = (b[field] ?? '').toLowerCase();
      return asc ? va.localeCompare(vb) : vb.localeCompare(va);
    });

    return lista;
  });

  readonly totalPages = computed(() =>
    Math.max(1, Math.ceil(this.ubicacionesFiltradas().length / this.pageSize()))
  );

  readonly ubicacionesPaginadas = computed(() => {
    const page = Math.min(this.currentPage(), this.totalPages());
    const size = this.pageSize();
    const start = (page - 1) * size;
    return this.ubicacionesFiltradas().slice(start, start + size);
  });

  readonly pageNumbers = computed(() =>
    Array.from({ length: this.totalPages() }, (_, i) => i + 1)
  );

  ngOnInit(): void {
    this.cargarAlmacenes();
  }

  // --- CARGA DE DATOS ---

  cargarAlmacenes(): void {
    this.loading.set(true);
    this.errorMessage.set(null);

    this.almacenesService.getAlmacenes().subscribe({
      next: (alms) => {
        const activos = alms.filter((a) => a.activo);
        this.almacenes.set(activos);

        if (activos.length > 0) {
          const primero = activos[0].id!;
          this.selectedAlmacenId.set(primero);
          this.cargarUbicaciones(primero);
        } else {
          this.loading.set(false);
        }
      },
      error: (err) => {
        console.error('Error al cargar almacenes:', err);
        this.errorMessage.set('No se pudo obtener la lista de almacenes.');
        this.loading.set(false);
      },
    });
  }

  cargarUbicaciones(almacenId: number): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.ubicaciones.set([]);
    this.currentPage.set(1);

    this.ubicacionesService.getUbicaciones(almacenId).subscribe({
      next: (ubics) => {
        this.ubicaciones.set(ubics);
        this.loading.set(false);
      },
      error: (err) => {
        console.error('Error al cargar ubicaciones:', err);
        this.errorMessage.set('No se pudo obtener las ubicaciones del almacén.');
        this.loading.set(false);
      },
    });
  }

  /** Llamado cuando el usuario cambia el almacén en el selector */
  onAlmacenChange(nuevoId: number | string | null): void {
    const id = nuevoId ? Number(nuevoId) : null;
    this.selectedAlmacenId.set(id);
    if (id) {
      this.cargarUbicaciones(id);
    } else {
      this.ubicaciones.set([]);
    }
  }

  // --- ORDENAMIENTO ---

  toggleSort(field: 'nombre' | 'nombreAlmacen'): void {
    if (this.sortField() === field) {
      this.sortAsc.update((v) => !v);
    } else {
      this.sortField.set(field);
      this.sortAsc.set(true);
    }
  }

  // --- MODAL CREACIÓN / EDICIÓN ---

  abrirModalCrear(): void {
    this.isEditing.set(false);
    this.editingId.set(null);
    this.formNombre = '';
    this.showModal.set(true);
  }

  abrirModalEditar(ubicacion: UbicacionResponse): void {
    this.isEditing.set(true);
    this.editingId.set(ubicacion.id);
    this.formNombre = ubicacion.nombre;
    this.showModal.set(true);
  }

  cerrarModal(): void {
    this.showModal.set(false);
  }

  guardarUbicacion(): void {
    const nombre = this.formNombre.trim();
    if (!nombre) {
      alert('El nombre de la ubicación es obligatorio.');
      return;
    }
    if (nombre.length > 50) {
      alert('El nombre no puede superar los 50 caracteres.');
      return;
    }

    const almacenId = this.selectedAlmacenId();
    if (!almacenId) {
      alert('Seleccione un almacén primero.');
      return;
    }

    this.saving.set(true);

    if (this.isEditing()) {
      const id = this.editingId()!;
      this.ubicacionesService
        .updateUbicacion(almacenId, id, { nombre })
        .subscribe({
          next: (actualizada) => {
            this.ubicaciones.update((prev) =>
              prev.map((u) => (u.id === id ? actualizada : u))
            );
            this.saving.set(false);
            this.cerrarModal();
          },
          error: (err) => {
            console.error('Error al actualizar ubicación:', err);
            const msg = err.error?.message || 'Error al actualizar la ubicación.';
            alert(msg);
            this.saving.set(false);
          },
        });
    } else {
      this.ubicacionesService
        .createUbicacion(almacenId, { nombre })
        .subscribe({
          next: (nueva) => {
            this.ubicaciones.update((prev) => [...prev, nueva]);
            this.saving.set(false);
            this.cerrarModal();
          },
          error: (err) => {
            console.error('Error al crear ubicación:', err);
            const msg = err.error?.message || 'Error al crear la ubicación.';
            alert(msg);
            this.saving.set(false);
          },
        });
    }
  }

  // --- ELIMINAR ---

  confirmarEliminar(ubicacion: UbicacionResponse): void {
    this.deletingId.set(ubicacion.id);
    this.deletingNombre.set(ubicacion.nombre);
    this.showDeleteConfirm.set(true);
  }

  cancelarEliminar(): void {
    this.showDeleteConfirm.set(false);
    this.deletingId.set(null);
    this.deletingNombre.set('');
  }

  eliminarUbicacion(): void {
    const id = this.deletingId();
    const almacenId = this.selectedAlmacenId();
    if (!id || !almacenId) return;

    this.saving.set(true);

    this.ubicacionesService.deleteUbicacion(almacenId, id).subscribe({
      next: () => {
        this.ubicaciones.update((prev) => prev.filter((u) => u.id !== id));
        this.saving.set(false);
        this.cancelarEliminar();
      },
      error: (err) => {
        console.error('Error al eliminar ubicación:', err);
        const msg = err.error?.message || 'No se pudo eliminar la ubicación.';
        alert(msg);
        this.saving.set(false);
      },
    });
  }

  // --- PAGINACIÓN ---

  cambiarPagina(pagina: number): void {
    if (pagina >= 1 && pagina <= this.totalPages()) {
      this.currentPage.set(pagina);
    }
  }
}
