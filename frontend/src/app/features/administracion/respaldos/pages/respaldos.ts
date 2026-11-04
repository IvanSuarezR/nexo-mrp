import { DatePipe, DecimalPipe, KeyValue, KeyValuePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ConfirmationService, MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { SelectModule } from 'primeng/select';
import { TooltipModule } from 'primeng/tooltip';
import { TenantThemeService } from '@core/theme/tenant-theme.service';
import { SelectorModulos } from '../components/selector-modulos';
import {
  ModuloRespaldo,
  ProgramacionRespaldo,
  Respaldo,
  RespaldosService,
  Restauracion,
} from '../services/respaldos.service';

/**
 * Respaldos de la empresa: generación total o por módulo, descarga, restauración y programación de
 * respaldos automáticos según el plan contratado.
 */
@Component({
  selector: 'app-respaldos',
  imports: [DatePipe, DecimalPipe, KeyValuePipe, FormsModule, DialogModule, SelectModule, TooltipModule, SelectorModulos],
  templateUrl: './respaldos.html',
})
export class Respaldos implements OnInit {
  private readonly servicio = inject(RespaldosService);
  private readonly mensajes = inject(MessageService);
  private readonly confirmacion = inject(ConfirmationService);
  private readonly tema = inject(TenantThemeService);

  readonly modulos = signal<ModuloRespaldo[]>([]);
  readonly respaldos = signal<Respaldo[]>([]);
  readonly programacion = signal<ProgramacionRespaldo | null>(null);
  readonly cargando = signal(false);
  readonly generando = signal(false);
  readonly restaurando = signal(false);
  readonly guardandoProgramacion = signal(false);
  readonly resultado = signal<Restauracion | null>(null);

  /** Módulos marcados para generar; vacío = todos. */
  readonly seleccion = signal<Set<string>>(new Set());
  readonly todos = computed(() => this.seleccion().size === 0 || this.seleccion().size === this.modulos().length);

  // Diálogo de restauración
  readonly restaurarDe = signal<Respaldo | null>(null);
  modoRestauracion: 'COMPLETA' | 'MODULOS' = 'MODULOS';
  readonly modulosRestauracion = signal<Set<string>>(new Set());
  /** Los módulos se muestran en el orden que devuelve el servidor, no alfabético. */
  readonly enOrden = (_a: KeyValue<string, number>, _b: KeyValue<string, number>): number => 0;

  // Formulario de programación
  activo = false;
  frecuencia: 'DIARIA' | 'SEMANAL' = 'DIARIA';
  hora = 2;
  retener = 7;
  readonly frecuencias = [
    { value: 'DIARIA', label: 'Todos los días' },
    { value: 'SEMANAL', label: 'Cada lunes' },
  ];
  readonly horas = Array.from({ length: 24 }, (_, h) => ({ value: h, label: `${String(h).padStart(2, '0')}:00` }));

  ngOnInit(): void {
    this.servicio.modulos().subscribe((modulos) => this.modulos.set(modulos));
    this.cargar();
    this.servicio.programacion().subscribe({
      next: (p) => this.aplicarProgramacion(p),
      error: () => this.programacion.set(null),
    });
  }

  cargar(): void {
    this.cargando.set(true);
    this.servicio.listar().subscribe({
      next: (lista) => {
        this.respaldos.set(lista);
        this.cargando.set(false);
      },
      error: (err: HttpErrorResponse) => {
        this.cargando.set(false);
        this.error('No se pudieron cargar los respaldos', err);
      },
    });
  }

  alternarModulo(codigo: string): void {
    const nueva = new Set(this.seleccion());
    if (nueva.has(codigo)) {
      nueva.delete(codigo);
    } else {
      nueva.add(codigo);
    }
    this.seleccion.set(nueva);
  }

  generar(): void {
    this.generando.set(true);
    this.servicio.generar(this.todos() ? [] : [...this.seleccion()]).subscribe({
      next: (r) => {
        this.generando.set(false);
        this.mensajes.add({
          severity: 'success',
          summary: 'Respaldo generado',
          detail: `${r.registros} registros guardados de forma segura.`,
        });
        this.cargar();
      },
      error: (err: HttpErrorResponse) => {
        this.generando.set(false);
        this.error('No se pudo generar el respaldo', err);
      },
    });
  }

  descargar(respaldo: Respaldo): void {
    this.servicio.descargar(respaldo.id).subscribe({
      next: (blob) => {
        const url = URL.createObjectURL(blob);
        const enlace = document.createElement('a');
        enlace.href = url;
        enlace.download = `respaldo-${respaldo.id}.json.gz`;
        enlace.click();
        URL.revokeObjectURL(url);
      },
      error: (err: HttpErrorResponse) => this.error('No se pudo descargar el respaldo', err),
    });
  }

  abrirRestauracion(respaldo: Respaldo): void {
    this.restaurarDe.set(respaldo);
    this.modoRestauracion = 'MODULOS';
    this.modulosRestauracion.set(new Set(this.modulosDe(respaldo)));
    this.resultado.set(null);
  }

  alternarModuloRestauracion(codigo: string): void {
    const nueva = new Set(this.modulosRestauracion());
    if (!nueva.delete(codigo)) {
      nueva.add(codigo);
    }
    this.modulosRestauracion.set(nueva);
  }

  confirmarRestauracion(): void {
    const respaldo = this.restaurarDe();
    if (!respaldo) {
      return;
    }
    const completa = this.modoRestauracion === 'COMPLETA';
    this.confirmacion.confirm({
      header: completa ? 'Restauración completa' : 'Restaurar módulos',
      message: completa
        ? 'Todos los datos de la empresa volverán al momento de este respaldo. Lo creado después se perderá. ¿Continuar?'
        : 'Los registros de los módulos elegidos volverán a su estado del respaldo. Lo creado después se conserva, salvo en la configuración, que queda igual al respaldo. ¿Continuar?',
      acceptLabel: 'Restaurar',
      rejectLabel: 'Cancelar',
      accept: () => this.restaurar(respaldo, completa),
    });
  }

  private restaurar(respaldo: Respaldo, completa: boolean): void {
    this.restaurando.set(true);
    this.servicio.restaurar(respaldo.id, completa ? 'COMPLETA' : 'MODULOS', [...this.modulosRestauracion()]).subscribe({
      next: (r) => {
        this.restaurando.set(false);
        this.resultado.set(r);
        this.restaurarDe.set(null);
        if (r.modulos.includes('CONFIGURACION')) {
          // La apariencia guardada se ve de inmediato, sin volver a entrar.
          this.tema.loadAuthenticated().subscribe();
        }
        this.mensajes.add({
          severity: 'success',
          summary: 'Restauración terminada',
          detail: `${r.totalFilas} registros restaurados en ${(r.duracionMs / 1000).toFixed(1)} s.`,
        });
      },
      error: (err: HttpErrorResponse) => {
        this.restaurando.set(false);
        this.error('No se pudo restaurar', err);
      },
    });
  }

  eliminar(respaldo: Respaldo): void {
    this.confirmacion.confirm({
      header: 'Eliminar respaldo',
      message: '¿Eliminar este respaldo? El archivo se borrará y no se podrá recuperar.',
      acceptLabel: 'Eliminar',
      rejectLabel: 'Cancelar',
      accept: () =>
        this.servicio.eliminar(respaldo.id).subscribe({
          next: () => this.cargar(),
          error: (err: HttpErrorResponse) => this.error('No se pudo eliminar el respaldo', err),
        }),
    });
  }

  guardarProgramacion(): void {
    this.guardandoProgramacion.set(true);
    this.servicio
      .programar({ activo: this.activo, frecuencia: this.frecuencia, hora: this.hora, retener: this.retener })
      .subscribe({
        next: (p) => {
          this.guardandoProgramacion.set(false);
          this.aplicarProgramacion(p);
          this.mensajes.add({ severity: 'success', summary: 'Programación guardada' });
        },
        error: (err: HttpErrorResponse) => {
          this.guardandoProgramacion.set(false);
          this.error('No se pudo guardar la programación', err);
        },
      });
  }

  modulosDe(respaldo: Respaldo): string[] {
    return respaldo.modulos[0] === 'TODOS' ? this.modulos().map((m) => m.codigo) : respaldo.modulos;
  }

  modulosDisponibles(respaldo: Respaldo): ModuloRespaldo[] {
    const incluidos = new Set(this.modulosDe(respaldo));
    return this.modulos().filter((m) => incluidos.has(m.codigo));
  }

  nombreModulo(codigo: string): string {
    return codigo === 'TODOS' ? 'Todos los módulos' : (this.modulos().find((m) => m.codigo === codigo)?.nombre ?? codigo);
  }

  tamano(bytes: number): string {
    return bytes < 1024 ? `${bytes} B` : bytes < 1048576 ? `${(bytes / 1024).toFixed(1)} KB` : `${(bytes / 1048576).toFixed(1)} MB`;
  }

  private aplicarProgramacion(p: ProgramacionRespaldo): void {
    this.programacion.set(p);
    this.activo = p.activo;
    this.frecuencia = p.frecuencia;
    this.hora = p.hora;
    this.retener = p.retener;
  }

  private error(resumen: string, err: HttpErrorResponse): void {
    this.mensajes.add({ severity: 'error', summary: resumen, detail: err.error?.message ?? err.error?.detail ?? '' });
  }
}
