import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../../core/auth/auth.service';
import {
  FiltrosNotificacion,
  Notificacion,
  PreferenciaNotificacion,
  SeveridadNotificacion,
  TipoNotificacion,
  TIPO_NOTIFICACION_LABEL,
} from '../models/notificacion.model';
import { NotificacionesService } from '../services/notificaciones.service';
import { NotificacionesStore } from '../services/notificaciones.store';
import { LegiblePipe } from '@shared/pipes/legible.pipe';

@Component({
  selector: 'app-notificaciones-page',
  standalone: true,
  imports: [LegiblePipe, CommonModule, FormsModule],
  templateUrl: './notificaciones.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class NotificacionesPage implements OnInit {
  readonly store = inject(NotificacionesStore);
  private readonly service = inject(NotificacionesService);
  private readonly auth = inject(AuthService);

  readonly tipo = signal<TipoNotificacion | ''>('');
  readonly severidad = signal<SeveridadNotificacion | ''>('');
  readonly desde = signal('');
  readonly hasta = signal('');
  readonly soloNoLeidas = signal(false);
  readonly preferencias = signal<PreferenciaNotificacion[]>([]);
  readonly guardandoPreferencias = signal(false);
  readonly mensaje = signal<string | null>(null);
  readonly canEdit = computed(() => this.auth.hasPermission('NOTIFICACIONES_EDITAR'));

  ngOnInit(): void {
    this.aplicarFiltros();
    this.service.obtenerPreferencias().subscribe({
      next: (preferencias) => this.preferencias.set(preferencias),
    });
  }

  aplicarFiltros(): void {
    const filtros: FiltrosNotificacion = {
      tipo: this.tipo() || undefined,
      severidad: this.severidad() || undefined,
      desde: this.desde() ? new Date(`${this.desde()}T00:00:00`).toISOString() : undefined,
      hasta: this.hasta() ? new Date(`${this.hasta()}T23:59:59.999`).toISOString() : undefined,
      soloNoLeidas: this.soloNoLeidas(),
    };
    this.store.cargar(filtros);
  }

  limpiarFiltros(): void {
    this.tipo.set('');
    this.severidad.set('');
    this.desde.set('');
    this.hasta.set('');
    this.soloNoLeidas.set(false);
    this.aplicarFiltros();
  }

  abrir(item: Notificacion): void {
    this.store.marcarLeida(item);
  }

  cambiarPreferencia(tipo: TipoNotificacion, habilitada: boolean): void {
    this.preferencias.update((items) =>
      items.map((item) => (item.tipo === tipo ? { ...item, habilitada } : item))
    );
  }

  guardarPreferencias(): void {
    if (!this.canEdit()) return;
    this.guardandoPreferencias.set(true);
    this.service.actualizarPreferencias(this.preferencias()).subscribe({
      next: (preferencias) => {
        this.preferencias.set(preferencias);
        this.guardandoPreferencias.set(false);
        this.mensaje.set('Preferencias guardadas correctamente.');
      },
      error: () => {
        this.guardandoPreferencias.set(false);
        this.mensaje.set('No se pudieron guardar las preferencias.');
      },
    });
  }

  tipoLabel(tipo: TipoNotificacion): string {
    return TIPO_NOTIFICACION_LABEL[tipo] ?? tipo;
  }

  severidadClass(severidad: SeveridadNotificacion): string {
    if (severidad === 'CRITICA') return 'bg-red-100 text-red-700';
    if (severidad === 'ADVERTENCIA') return 'bg-amber-100 text-amber-700';
    return 'bg-blue-100 text-blue-700';
  }
}
