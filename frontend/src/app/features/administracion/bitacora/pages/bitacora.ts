import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { PaginatorModule, PaginatorState } from 'primeng/paginator';
import { SelectModule } from 'primeng/select';
import { SkeletonModule } from 'primeng/skeleton';
import { TooltipModule } from 'primeng/tooltip';
import { AuthService } from '@core/auth/auth.service';
import {
  FiltroBitacora,
  OPERACIONES_BITACORA,
  RegistroBitacora,
  VerificacionBitacora,
} from '../models/bitacora.models';
import { BitacoraService } from '../services/bitacora.service';

/**
 * Bitácora de auditoría: quién hizo qué, cuándo y desde dónde. El Admin ve su empresa y el
 * Super Admin la plataforma. Cada consulta y verificación también queda registrada.
 */
@Component({
  selector: 'app-bitacora',
  imports: [DatePipe, FormsModule, PaginatorModule, SelectModule, SkeletonModule, TooltipModule],
  templateUrl: './bitacora.html',
})
export class Bitacora implements OnInit {
  private readonly servicio = inject(BitacoraService);
  readonly esSuperAdmin = inject(AuthService).esSuperAdmin;

  readonly operaciones = [{ value: '', label: 'Todas las operaciones' }, ...OPERACIONES_BITACORA];
  readonly resultados = [
    { value: '', label: 'Todos los resultados' },
    { value: 'EXITO', label: 'Exitosos' },
    { value: 'ERROR', label: 'Con error o rechazados' },
  ];

  filtro: FiltroBitacora = { usuario: '', operacion: '', ip: '', resultado: '', desde: '', hasta: '' };

  readonly registros = signal<RegistroBitacora[]>([]);
  readonly total = signal(0);
  readonly pagina = signal(0);
  readonly tamano = signal(20);
  readonly cargando = signal(false);
  readonly error = signal<string | null>(null);
  readonly archivosCifrados = signal(false);
  readonly expandido = signal<number | null>(null);
  readonly verificando = signal(false);
  readonly verificacion = signal<VerificacionBitacora | null>(null);

  ngOnInit(): void {
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.error.set(null);
    this.servicio.consultar(this.filtro, this.pagina(), this.tamano()).subscribe({
      next: (pagina) => {
        this.registros.set(pagina.registros);
        this.total.set(pagina.total);
        this.archivosCifrados.set(pagina.archivosCifrados);
        this.cargando.set(false);
      },
      error: (err: HttpErrorResponse) => {
        this.cargando.set(false);
        this.error.set(err.error?.message ?? 'No se pudo cargar la bitácora.');
      },
    });
  }

  buscar(): void {
    this.pagina.set(0);
    this.cargar();
  }

  limpiar(): void {
    this.filtro = { usuario: '', operacion: '', ip: '', resultado: '', desde: '', hasta: '' };
    this.buscar();
  }

  cambiarPagina(evento: PaginatorState): void {
    this.pagina.set(evento.page ?? 0);
    this.tamano.set(evento.rows ?? 20);
    this.cargar();
  }

  verificar(): void {
    this.verificando.set(true);
    this.servicio.verificar().subscribe({
      next: (resultado) => {
        this.verificacion.set(resultado);
        this.verificando.set(false);
      },
      error: (err: HttpErrorResponse) => {
        this.verificando.set(false);
        this.verificacion.set({
          integra: false,
          registrosVerificados: 0,
          registroRoto: null,
          detalle: err.error?.message ?? 'No se pudo verificar la bitácora.',
        });
      },
    });
  }

  alternar(id: number): void {
    this.expandido.set(this.expandido() === id ? null : id);
  }

  etiquetaOperacion(codigo: string): string {
    return OPERACIONES_BITACORA.find((o) => o.value === codigo)?.label ?? codigo;
  }

  claseOperacion(codigo: string): string {
    if (codigo === 'ACCESO_DENEGADO' || codigo === 'INICIO_SESION_FALLIDO' || codigo === 'NO_AUTENTICADO') {
      return 'bg-rose-50 text-rose-700 border-rose-200';
    }
    if (codigo.startsWith('INICIO_SESION') || codigo === 'CIERRE_SESION') {
      return 'bg-indigo-50 text-indigo-700 border-indigo-200';
    }
    if (codigo === 'ELIMINAR') {
      return 'bg-amber-50 text-amber-700 border-amber-200';
    }
    if (codigo.endsWith('BITACORA')) {
      return 'bg-slate-50 text-slate-600 border-slate-200';
    }
    return 'bg-emerald-50 text-emerald-700 border-emerald-200';
  }

  claseResultado(codigo: number): string {
    return codigo < 400
      ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
      : 'bg-rose-50 text-rose-700 border-rose-200';
  }
}
