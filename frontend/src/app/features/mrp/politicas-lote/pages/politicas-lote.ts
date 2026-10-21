import { CommonModule, DecimalPipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { forkJoin, of } from 'rxjs';
import { catchError, map } from 'rxjs/operators';
import { MessageService } from 'primeng/api';
import { TableModule } from 'primeng/table';
import { SelectModule } from 'primeng/select';
import { InputNumberModule } from 'primeng/inputnumber';
import { TooltipModule } from 'primeng/tooltip';
import { ToastModule } from 'primeng/toast';
import { ArticuloResponse, TipoArticulo } from '@shared/models/articulo.models';
import {
  ParametroPlanificacionResponse,
  PoliticaLote,
  UpdateParametroPlanificacionRequest,
} from '@shared/models/planificacion.model';
import { MrpService } from '../../services/mrp.service';
import { PoliticaLoteDialog } from '../components/politica-lote-dialog';

export interface ArticuloPoliticaRow {
  articulo: ArticuloResponse;
  parametros?: ParametroPlanificacionResponse;
  // Campos editables interactivos en la fila:
  politicaLote: PoliticaLote;
  loteMinimo: number;
  loteMultiplo: number;
  periodosPoq: number;
  stockSeguridad: number;
  puntoReorden: number;
  isModified: boolean;
  isSaving: boolean;
}

interface OpcionFiltro {
  label: string;
  value: string;
}

@Component({
  selector: 'app-politicas-lote',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    TableModule,
    SelectModule,
    InputNumberModule,
    TooltipModule,
    ToastModule,
    PoliticaLoteDialog,
  ],
  providers: [MessageService],
  templateUrl: './politicas-lote.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PoliticasLotePage implements OnInit {
  private readonly mrpService = inject(MrpService);
  private readonly messageService = inject(MessageService);

  readonly rows = signal<ArticuloPoliticaRow[]>([]);
  readonly articulosConPolitica = this.rows;
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  // Filtros reactivos
  readonly filtroTexto = signal('');
  readonly filtroPolitica = signal<string>('');
  readonly filtroTipo = signal<string>('');

  // Control del modal detallado
  readonly dialogVisible = signal(false);
  readonly articuloSeleccionado = signal<ArticuloResponse | null>(null);

  // Opciones de dropdowns de política para las filas
  readonly opcionesPoliticaFila: { label: string; value: PoliticaLote }[] = [
    { label: 'Lote a Lote (L4L)', value: 'LOTE_A_LOTE' },
    { label: 'Cantidad Fija (FOQ)', value: 'CANTIDAD_FIJA' },
    { label: 'Período Orden (POQ)', value: 'POQ' },
  ];

  // Opciones de filtro
  readonly opcionesPolitica: OpcionFiltro[] = [
    { label: 'Todas las políticas', value: '' },
    { label: 'Lote a lote (L4L)', value: 'LOTE_A_LOTE' },
    { label: 'Cantidad fija (FOQ)', value: 'CANTIDAD_FIJA' },
    { label: 'Período orden (POQ)', value: 'POQ' },
  ];

  readonly opcionesTipoArticulo: OpcionFiltro[] = [
    { label: 'Todos los tipos', value: '' },
    { label: 'Producto Terminado', value: 'PRODUCTO_TERMINADO' },
    { label: 'Subensamble', value: 'SUBENSAMBLE' },
    { label: 'Componente', value: 'COMPONENTE' },
    { label: 'Materia Prima', value: 'MATERIA_PRIMA' },
  ];

  // Métricas calculadas
  readonly totalArticulos = computed(() => this.rows().length);

  readonly conteoLoteALote = computed(() => {
    return this.rows().filter((r) => r.politicaLote === 'LOTE_A_LOTE').length;
  });

  readonly conteoCantidadFija = computed(() => {
    return this.rows().filter((r) => r.politicaLote === 'CANTIDAD_FIJA').length;
  });

  readonly conteoPoq = computed(() => {
    return this.rows().filter((r) => r.politicaLote === 'POQ').length;
  });

  readonly hayFiltrosActivos = computed(() => {
    return (
      this.filtroTexto().trim().length > 0 ||
      this.filtroPolitica().length > 0 ||
      this.filtroTipo().length > 0
    );
  });

  readonly rowsFiltradas = computed(() => {
    let result = this.rows();
    const texto = this.filtroTexto().trim().toLowerCase();
    const pol = this.filtroPolitica() as PoliticaLote | '';
    const tipo = this.filtroTipo();

    if (texto) {
      result = result.filter(
        (item) =>
          item.articulo.codigo.toLowerCase().includes(texto) ||
          item.articulo.descripcion.toLowerCase().includes(texto)
      );
    }

    if (pol) {
      result = result.filter((item) => item.politicaLote === pol);
    }

    if (tipo) {
      result = result.filter((item) => item.articulo.tipo === tipo);
    }

    return result;
  });

  readonly articulosFiltrados = this.rowsFiltradas;

  ngOnInit(): void {
    this.cargarDatos();
  }

  cargarDatos(): void {
    this.loading.set(true);
    this.error.set(null);

    this.mrpService.getArticulos().subscribe({
      next: (articulos) => {
        if (!articulos || articulos.length === 0) {
          this.rows.set([]);
          this.loading.set(false);
          return;
        }

        // Consultar parámetros de planificación de cada artículo en paralelo con fallback seguro
        const requests = articulos.map((art) =>
          this.mrpService.getParametrosPlanificacion(art.id).pipe(
            map((params) => ({ articulo: art, parametros: params })),
            catchError(() =>
              of({
                articulo: art,
                parametros: {
                  id: 0,
                  idArticulo: art.id,
                  codigoArticulo: art.codigo,
                  descripcionArticulo: art.descripcion,
                  stockSeguridad: 0,
                  puntoReorden: 0,
                  loteMinimo: 1,
                  loteMultiplo: 1,
                  politicaLote: 'LOTE_A_LOTE' as PoliticaLote,
                  periodosPoq: 2,
                },
              })
            )
          )
        );

        forkJoin(requests).subscribe({
          next: (items) => {
            const mappedRows: ArticuloPoliticaRow[] = items.map((item) => ({
              articulo: item.articulo,
              parametros: item.parametros,
              politicaLote: item.parametros?.politicaLote ?? 'LOTE_A_LOTE',
              loteMinimo: item.parametros?.loteMinimo ?? 1,
              loteMultiplo: item.parametros?.loteMultiplo ?? 1,
              periodosPoq: item.parametros?.periodosPoq ?? 2,
              stockSeguridad: item.parametros?.stockSeguridad ?? 0,
              puntoReorden: item.parametros?.puntoReorden ?? 0,
              isModified: false,
              isSaving: false,
            }));
            this.rows.set(mappedRows);
            this.loading.set(false);
          },
          error: () => {
            const fallbackRows: ArticuloPoliticaRow[] = articulos.map((art) => ({
              articulo: art,
              parametros: undefined,
              politicaLote: 'LOTE_A_LOTE',
              loteMinimo: 1,
              loteMultiplo: 1,
              periodosPoq: 2,
              stockSeguridad: 0,
              puntoReorden: 0,
              isModified: false,
              isSaving: false,
            }));
            this.rows.set(fallbackRows);
            this.loading.set(false);
          },
        });
      },
      error: (err) => {
        this.loading.set(false);
        const msg =
          err?.error?.message ||
          'No se pudo conectar con el servidor para consultar los artículos y sus políticas.';
        this.error.set(msg);
      },
    });
  }

  onPoliticaChange(row: ArticuloPoliticaRow, nuevaPolitica: PoliticaLote): void {
    row.politicaLote = nuevaPolitica;
    row.isModified = true;
    this.triggerSignalUpdate();
  }

  onCampoChange(row: ArticuloPoliticaRow): void {
    row.isModified = true;
    this.triggerSignalUpdate();
  }

  private triggerSignalUpdate(): void {
    this.rows.update((list) => [...list]);
  }

  guardarFila(row: ArticuloPoliticaRow): void {
    const stockSeg = Number(row.stockSeguridad) || 0;
    const puntoReord = Math.max(Number(row.puntoReorden) || 0, stockSeg);
    const loteMin = Math.max(Number(row.loteMinimo) || 1, 0.0001);
    const loteMult = Math.max(Number(row.loteMultiplo) || 1, 0.0001);
    const poq = Math.max(Number(row.periodosPoq) || 2, 1);

    const request: UpdateParametroPlanificacionRequest = {
      stockSeguridad: stockSeg,
      puntoReorden: puntoReord,
      loteMinimo: loteMin,
      loteMultiplo: loteMult,
      politicaLote: row.politicaLote,
      periodosPoq: poq,
    };

    row.isSaving = true;
    this.triggerSignalUpdate();

    this.mrpService.updateParametrosPlanificacion(row.articulo.id, request).subscribe({
      next: (resp) => {
        row.parametros = resp;
        row.stockSeguridad = resp.stockSeguridad;
        row.puntoReorden = resp.puntoReorden;
        row.loteMinimo = resp.loteMinimo;
        row.loteMultiplo = resp.loteMultiplo;
        row.politicaLote = resp.politicaLote;
        row.periodosPoq = resp.periodosPoq ?? 2;
        row.isModified = false;
        row.isSaving = false;
        this.triggerSignalUpdate();

        this.messageService.add({
          severity: 'success',
          summary: 'Política Actualizada',
          detail: `Artículo ${row.articulo.codigo}: Política ${this.labelPolitica(resp.politicaLote)} guardada`,
        });
      },
      error: (err) => {
        row.isSaving = false;
        this.triggerSignalUpdate();
        const msg =
          err?.error?.message ??
          'No se pudo actualizar los parámetros de planificación del artículo.';
        this.messageService.add({
          severity: 'error',
          summary: 'Error al Guardar',
          detail: msg,
        });
      },
    });
  }

  labelPolitica(pol: PoliticaLote): string {
    switch (pol) {
      case 'CANTIDAD_FIJA':
        return 'Cantidad Fija (FOQ)';
      case 'POQ':
        return 'Período Orden (POQ)';
      default:
        return 'Lote a Lote (L4L)';
    }
  }

  abrirModalConfiguracion(articulo: ArticuloResponse): void {
    this.articuloSeleccionado.set(articulo);
    this.dialogVisible.set(true);
  }

  onParametrosGuardados(nuevosParametros: ParametroPlanificacionResponse): void {
    this.rows.update((lista) =>
      lista.map((item) => {
        if (item.articulo.id === nuevosParametros.idArticulo) {
          return {
            ...item,
            parametros: nuevosParametros,
            politicaLote: nuevosParametros.politicaLote,
            loteMinimo: nuevosParametros.loteMinimo,
            loteMultiplo: nuevosParametros.loteMultiplo,
            periodosPoq: nuevosParametros.periodosPoq ?? 2,
            stockSeguridad: nuevosParametros.stockSeguridad,
            puntoReorden: nuevosParametros.puntoReorden,
            isModified: false,
          };
        }
        return item;
      })
    );
  }

  limpiarFiltros(): void {
    this.filtroTexto.set('');
    this.filtroPolitica.set('');
    this.filtroTipo.set('');
  }

  formatTipoArticulo(tipo?: TipoArticulo): string {
    switch (tipo) {
      case 'PRODUCTO_TERMINADO':
        return 'Prod. Terminado';
      case 'SUBENSAMBLE':
        return 'Subensamble';
      case 'COMPONENTE':
        return 'Componente';
      case 'MATERIA_PRIMA':
        return 'Materia Prima';
      default:
        return tipo || '—';
    }
  }
}
