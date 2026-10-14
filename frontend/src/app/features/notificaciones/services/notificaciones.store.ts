import { computed, inject, Injectable, signal } from '@angular/core';
import { FiltrosNotificacion, Notificacion } from '../models/notificacion.model';
import { NotificacionesService } from './notificaciones.service';

@Injectable({ providedIn: 'root' })
export class NotificacionesStore {
  private readonly service = inject(NotificacionesService);

  readonly notificaciones = signal<Notificacion[]>([]);
  readonly previsualizacion = signal<Notificacion[]>([]);
  readonly noLeidas = signal(0);
  readonly cargando = signal(false);
  readonly cargandoRecientes = signal(false);
  readonly error = signal<string | null>(null);
  readonly recientes = computed(() => this.previsualizacion().slice(0, 5));

  cargarResumen(): void {
    this.service.resumen().subscribe({
      next: ({ noLeidas }) => this.noLeidas.set(noLeidas),
      error: () => undefined,
    });
  }

  cargar(filtros: FiltrosNotificacion = {}): void {
    this.cargando.set(true);
    this.error.set(null);
    this.service.listar(filtros).subscribe({
      next: (items) => {
        this.notificaciones.set(items);
        this.cargando.set(false);
        this.cargarResumen();
      },
      error: () => {
        this.error.set('No se pudieron cargar las notificaciones.');
        this.cargando.set(false);
      },
    });
  }

  cargarRecientes(): void {
    this.cargandoRecientes.set(true);
    this.service.listar({ soloNoLeidas: true }).subscribe({
      next: (items) => {
        this.previsualizacion.set(items);
        this.cargandoRecientes.set(false);
      },
      error: () => this.cargandoRecientes.set(false),
    });
  }

  marcarLeida(item: Notificacion): void {
    if (item.leida) return;
    this.service.marcarLeida(item.id).subscribe({
      next: (actualizada) => {
        this.notificaciones.update((items) =>
          items.map((n) => (n.id === actualizada.id ? actualizada : n))
        );
        this.previsualizacion.update((items) => items.filter((n) => n.id !== actualizada.id));
        this.noLeidas.update((cantidad) => Math.max(0, cantidad - 1));
      },
    });
  }

  marcarTodasLeidas(): void {
    this.service.marcarTodasLeidas().subscribe({
      next: () => {
        const ahora = new Date().toISOString();
        this.notificaciones.update((items) =>
          items.map((n) => ({ ...n, leida: true, leidaEn: n.leidaEn ?? ahora }))
        );
        this.previsualizacion.set([]);
        this.noLeidas.set(0);
      },
    });
  }
}
