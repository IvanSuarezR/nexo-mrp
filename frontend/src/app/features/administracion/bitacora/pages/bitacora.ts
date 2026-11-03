import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { PaginatorModule, PaginatorState } from 'primeng/paginator';
import { SelectModule } from 'primeng/select';
import { TooltipModule } from 'primeng/tooltip';
import { AuthService } from '@core/auth/auth.service';
import { BitacoraTabla } from '@shared/components/bitacora-tabla/bitacora-tabla';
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
  imports: [BitacoraTabla, FormsModule, PaginatorModule, SelectModule, TooltipModule],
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
}
