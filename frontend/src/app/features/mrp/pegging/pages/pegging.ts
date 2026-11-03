import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { SelectModule } from 'primeng/select';
import { TooltipModule } from 'primeng/tooltip';
import { ArticuloResponse } from '@shared/models/articulo.models';
import { MrpCorridaResponse, PeggingFilaResponse } from '../../models/mrp.models';
import { MrpService } from '../../services/mrp.service';
import { PeggingArbol } from '../components/pegging-arbol';
import { LegiblePipe } from '@shared/pipes/legible.pipe';

interface OpcionSelect {
  label: string;
  value: number | null;
}

/**
 * Pegging: rastreo de origen de una corrida MRP.
 *
 * Reutiliza `MrpService.getCorridas()` para el selector de corrida y admite `?corrida=` por query
 * param, de modo que desde `mrp/ejecucion` el botón "Ver pegging" navegue con el id elegido.
 */
@Component({
  selector: 'app-pegging-page',
  standalone: true,
  imports: [LegiblePipe, CommonModule, FormsModule, SelectModule, TooltipModule, PeggingArbol],
  templateUrl: './pegging.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PeggingPage implements OnInit {
  private readonly mrpService = inject(MrpService);
  private readonly route = inject(ActivatedRoute);

  readonly corridas = signal<MrpCorridaResponse[]>([]);
  readonly articulos = signal<ArticuloResponse[]>([]);
  readonly filas = signal<PeggingFilaResponse[]>([]);

  readonly corridaId = signal<number | null>(null);
  readonly articuloId = signal<number | null>(null);

  readonly loading = signal<boolean>(false);
  readonly cargandoCatalogos = signal<boolean>(false);
  readonly error = signal<string | null>(null);
  readonly consultado = signal<boolean>(false);

  readonly corridaOpciones = computed<OpcionSelect[]>(() =>
    this.corridas().map((c) => ({
      label: `${c.codigo} · ${new Date(c.fechaEjecucion).toLocaleDateString('es-ES')} · ${c.estado.charAt(0)}${c.estado.slice(1).toLowerCase()}`,
      value: c.id,
    })),
  );

  readonly articuloOpciones = computed<OpcionSelect[]>(() => [
    { label: 'Todos los artículos', value: null },
    // Un fantasma no tiene órdenes ni filas de pegging: sus componentes cuelgan del producto que lo usa.
    ...this.articulos()
      .filter((a) => a.origen !== 'FANTASMA')
      .map((a) => ({ label: `${a.codigo} – ${a.descripcion}`, value: a.id })),
  ]);

  readonly corridaSeleccionada = computed(() =>
    this.corridas().find((c) => c.id === this.corridaId()) ?? null,
  );

  readonly totalFilas = computed(() => this.filas().length);

  readonly totalAsignado = computed(() =>
    this.filas().reduce((suma, f) => suma + (f.cantidadAsignada ?? 0), 0),
  );

  ngOnInit(): void {
    const corridaParam = Number(this.route.snapshot.queryParamMap.get('corrida'));
    if (!Number.isNaN(corridaParam) && corridaParam > 0) {
      this.corridaId.set(corridaParam);
    }
    this.cargarCatalogos();
  }

  private cargarCatalogos(): void {
    this.cargandoCatalogos.set(true);

    this.mrpService.getCorridas().subscribe({
      next: (corridas) => {
        this.corridas.set(corridas ?? []);
        this.cargandoCatalogos.set(false);
        // Con la corrida de la query ya resuelta, se consulta el pegging de inmediato.
        if (this.corridaId() !== null) {
          this.consultar();
        }
      },
      error: () => {
        this.cargandoCatalogos.set(false);
        this.error.set('No se pudo cargar el historial de corridas MRP.');
      },
    });

    this.mrpService.getArticulos().subscribe({
      next: (articulos) => this.articulos.set(articulos ?? []),
      error: () => this.articulos.set([]),
    });
  }

  onCorridaChange(value: number | null): void {
    this.corridaId.set(value);
    this.filas.set([]);
    this.consultado.set(false);
    this.error.set(null);
  }

  onArticuloChange(value: number | null): void {
    this.articuloId.set(value);
    if (this.corridaId() !== null) {
      this.consultar();
    }
  }

  consultar(): void {
    const corridaId = this.corridaId();
    if (corridaId === null) {
      this.error.set('Selecciona una corrida MRP para consultar su pegging.');
      return;
    }

    this.loading.set(true);
    this.error.set(null);

    this.mrpService.getPegging(corridaId, this.articuloId()).subscribe({
      next: (filas) => {
        this.filas.set(filas ?? []);
        this.consultado.set(true);
        this.loading.set(false);
      },
      error: (err) => {
        this.filas.set([]);
        this.consultado.set(true);
        this.error.set(
          err.error?.message ?? err.error?.detail ?? 'No se pudo consultar el pegging de la corrida.',
        );
        this.loading.set(false);
      },
    });
  }
}
