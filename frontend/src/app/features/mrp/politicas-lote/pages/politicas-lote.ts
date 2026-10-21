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
import { TableModule } from 'primeng/table';
import { SelectModule } from 'primeng/select';
import { TooltipModule } from 'primeng/tooltip';
import { ToastModule } from 'primeng/toast';
import { ArticuloResponse, TipoArticulo } from '@shared/models/articulo.models';
import {
  ParametroPlanificacionResponse,
  PoliticaLote,
} from '@shared/models/planificacion.model';
import { MrpService } from '../../services/mrp.service';
import { PoliticaLoteDialog } from '../components/politica-lote-dialog';

export interface ArticuloConPolitica {
  articulo: ArticuloResponse;
  parametros?: ParametroPlanificacionResponse;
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
    DecimalPipe,
    FormsModule,
    TableModule,
    SelectModule,
    TooltipModule,
    ToastModule,
    PoliticaLoteDialog,
  ],
  templateUrl: './politicas-lote.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PoliticasLotePage implements OnInit {
  private readonly mrpService = inject(MrpService);

  readonly articulosConPolitica = signal<ArticuloConPolitica[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  // Filtros reactivos
  readonly filtroTexto = signal('');
  readonly filtroPolitica = signal<string>('');
  readonly filtroTipo = signal<string>('');

  // Control del modal
  readonly dialogVisible = signal(false);
  readonly articuloSeleccionado = signal<ArticuloResponse | null>(null);

  // Opciones de dropdowns
  readonly opcionesPolitica: OpcionFiltro[] = [
    { label: 'Todas las políticas', value: '' },
    { label: 'Lote a lote (L4L)', value: 'LOTE_A_LOTE' },
    { label: 'Cantidad fija (Mín/Mult)', value: 'CANTIDAD_FIJA' },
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
  readonly totalArticulos = computed(() => this.articulosConPolitica().length);

  readonly conteoLoteALote = computed(() => {
    return this.articulosConPolitica().filter(
      (a) => !a.parametros || a.parametros.politicaLote === 'LOTE_A_LOTE'
    ).length;
  });

  readonly conteoCantidadFija = computed(() => {
    return this.articulosConPolitica().filter(
      (a) => a.parametros?.politicaLote === 'CANTIDAD_FIJA'
    ).length;
  });

  readonly conteoPoq = computed(() => {
    return this.articulosConPolitica().filter(
      (a) => a.parametros?.politicaLote === 'POQ'
    ).length;
  });

  readonly hayFiltrosActivos = computed(() => {
    return (
      this.filtroTexto().trim().length > 0 ||
      this.filtroPolitica().length > 0 ||
      this.filtroTipo().length > 0
    );
  });

  readonly articulosFiltrados = computed(() => {
    let result = this.articulosConPolitica();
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
      result = result.filter((item) => {
        const itemPol = item.parametros?.politicaLote ?? 'LOTE_A_LOTE';
        return itemPol === pol;
      });
    }

    if (tipo) {
      result = result.filter((item) => item.articulo.tipo === tipo);
    }

    return result;
  });

  ngOnInit(): void {
    this.cargarDatos();
  }

  cargarDatos(): void {
    this.loading.set(true);
    this.error.set(null);

    this.mrpService.getArticulos().subscribe({
      next: (articulos) => {
        if (!articulos || articulos.length === 0) {
          this.articulosConPolitica.set([]);
          this.loading.set(false);
          return;
        }

        // Consultar parámetros de planificación de cada artículo en paralelo
        const requests = articulos.map((art) =>
          this.mrpService.getParametrosPlanificacion(art.id).pipe(
            map((params) => ({ articulo: art, parametros: params })),
            catchError(() => of({ articulo: art, parametros: undefined }))
          )
        );

        forkJoin(requests).subscribe({
          next: (items) => {
            this.articulosConPolitica.set(items);
            this.loading.set(false);
          },
          error: () => {
            // Si falla la consulta de parámetros individuales, al menos mostrar los artículos
            this.articulosConPolitica.set(
              articulos.map((art) => ({ articulo: art, parametros: undefined }))
            );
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

  abrirModalConfiguracion(articulo: ArticuloResponse): void {
    this.articuloSeleccionado.set(articulo);
    this.dialogVisible.set(true);
  }

  onParametrosGuardados(nuevosParametros: ParametroPlanificacionResponse): void {
    this.articulosConPolitica.update((lista) =>
      lista.map((item) => {
        if (item.articulo.id === nuevosParametros.idArticulo) {
          return {
            ...item,
            parametros: nuevosParametros,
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
