import { CommonModule } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { Articulo } from '../../../shared/models/articulo.models';
import {
  BomDetalleRequest,
  BomFlatItem,
  BomResponse,
  BomSummary,
  CreateBomRequest,
  EstadoBom,
  ExplosionNodoResponse,
  ImplosionItemResponse,
  UpdateBomRequest,
} from '../models/bom.model';
import { ArticulosService } from '../../../core/services/articulos.service';
import { BomService } from '../services/bom.service';

interface BomLineaForm {
  idComponente: number | null;
  cantidad: number;
  merma: number;
}

@Component({
  selector: 'app-bom',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './bom.html',
})
export class Bom implements OnInit {
  private readonly articulosService = inject(ArticulosService);
  private readonly bomService = inject(BomService);

  readonly articulos = signal<Articulo[]>([]);
  readonly todosLosArticulos = signal<Articulo[]>([]);
  readonly selectedArticulo = signal<Articulo | null>(null);
  readonly selectedBom = signal<BomResponse | null>(null);
  readonly explosionRoot = signal<ExplosionNodoResponse | null>(null);
  readonly flatItems = signal<BomFlatItem[]>([]);
  readonly implosionItems = signal<ImplosionItemResponse[]>([]);

  readonly activeTab = signal<'bom' | 'explosion' | 'implosion'>('explosion');
  readonly loadingArticulos = signal<boolean>(false);
  readonly loadingBom = signal<boolean>(false);
  readonly loadingImplosion = signal<boolean>(false);
  readonly savingBom = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);

  readonly searchTerm = signal<string>('');
  readonly filterTipo = signal<string>('');
  readonly filterEstado = signal<string>('');

  readonly showModal = signal<boolean>(false);
  readonly isEditingBom = signal<boolean>(false);
  readonly editingBomId = signal<number | null>(null);

  formIdArticuloPadre: number | null = null;
  formFecha = new Date().toISOString().substring(0, 10);
  formEstado: EstadoBom = 'ACTIVO';
  formLineas: BomLineaForm[] = [];

  readonly articulosFiltrados = computed(() => {
    const search = this.searchTerm().toLowerCase().trim();
    const tipo = this.filterTipo();

    return this.articulos().filter((item) => {
      const matchSearch =
        !search ||
        item.codigo.toLowerCase().includes(search) ||
        item.descripcion.toLowerCase().includes(search);

      const matchTipo = !tipo || item.tipo === tipo;

      return matchSearch && matchTipo;
    });
  });

  readonly articulosPadresDisponibles = computed(() => {
    return this.todosLosArticulos().filter(
      (a) => a.tipo === 'PRODUCTO_TERMINADO' || a.tipo === 'SUBENSAMBLE' || a.origen === 'FABRICADO',
    );
  });

  readonly bomSummary = computed<BomSummary>(() => {
    const art = this.selectedArticulo();
    const bom = this.selectedBom();
    const items = this.flatItems();

    const maxNivel = items.reduce((acc, curr) => Math.max(acc, curr.nivel), 0);
    const componentesHijos = items.filter((x) => x.nivel > 0).length;

    return {
      codigoBom: bom ? `BOM-${bom.id}` : art ? `BOM-${art.codigo}` : '—',
      productoTerminado: art ? `${art.codigo} - ${art.descripcion}` : 'Sin producto seleccionado',
      descripcion: art?.descripcion || 'Lista de materiales para fabricación.',
      nivelesEstructura: items.length > 0 ? maxNivel + 1 : 0,
      totalComponentes: componentesHijos,
      fechaActualizacion: bom?.fecha || '—',
      estado: (bom?.estado as EstadoBom) || 'ACTIVO',
    };
  });

  ngOnInit(): void {
    this.cargarArticulos();
  }

  flashSuccess(message: string): void {
    this.successMessage.set(message);
    setTimeout(() => this.successMessage.set(null), 3500);
  }

  cargarArticulos(): void {
    this.loadingArticulos.set(true);
    this.errorMessage.set(null);
    this.articulosService.getArticulos().subscribe({
      next: (data) => {
        this.todosLosArticulos.set(data);

        const fabricables = data.filter(
          (a) =>
            a.tipo === 'PRODUCTO_TERMINADO' || a.tipo === 'SUBENSAMBLE' || a.origen === 'FABRICADO',
        );

        const listado = fabricables.length > 0 ? fabricables : data;
        this.articulos.set(listado);

        if (listado.length > 0 && !this.selectedArticulo()) {
          this.seleccionarArticulo(listado[0]);
        }
        this.loadingArticulos.set(false);
      },
      error: (err) => {
        console.error('Error al cargar catálogo de artículos:', err);
        this.errorMessage.set('No se pudo cargar el catálogo de artículos.');
        this.loadingArticulos.set(false);
      },
    });
  }

  seleccionarArticulo(articulo: Articulo): void {
    this.selectedArticulo.set(articulo);
    if (!articulo.id) return;

    this.cargarBomYExplosion(articulo);
    if (this.activeTab() === 'implosion') {
      this.cargarImplosion(articulo.id);
    }
  }

  setTab(tab: 'bom' | 'explosion' | 'implosion'): void {
    this.activeTab.set(tab);
    const art = this.selectedArticulo();
    if (tab === 'implosion' && art?.id) {
      this.cargarImplosion(art.id);
    }
  }

  private cargarBomYExplosion(articulo: Articulo): void {
    this.loadingBom.set(true);
    this.flatItems.set([]);
    this.explosionRoot.set(null);

    this.bomService.getExplosion(articulo.id!).subscribe({
      next: (nodoRaiz) => {
        this.explosionRoot.set(nodoRaiz);
        this.flatItems.set(this.aplanarExplosion(nodoRaiz));
        this.loadingBom.set(false);
      },
      error: () => {
        this.flatItems.set([
          {
            id: articulo.id!,
            nivel: 0,
            codigo: articulo.codigo,
            descripcion: articulo.descripcion,
            cantidad: 1,
            cantidadAcumulada: 1,
            unidad: articulo.simboloUnidad || 'u',
            tipo: articulo.tipo,
            expanded: true,
            hasChildren: false,
          },
        ]);
        this.loadingBom.set(false);
      },
    });

    this.bomService.listBoms(articulo.id!).subscribe({
      next: (boms) => {
        const first = boms.length > 0 ? boms[0] : null;
        if (first?.id) {
          this.bomService.getBom(first.id).subscribe({
            next: (detalle) => this.selectedBom.set(detalle),
            error: () => this.selectedBom.set(first),
          });
        } else {
          this.selectedBom.set(null);
        }
      },
      error: () => {
        this.selectedBom.set(null);
      },
    });
  }

  cargarImplosion(articuloId: number): void {
    this.loadingImplosion.set(true);
    this.implosionItems.set([]);

    this.bomService.getImplosion(articuloId).subscribe({
      next: (items) => {
        this.implosionItems.set(items ?? []);
        this.loadingImplosion.set(false);
      },
      error: (err) => {
        console.warn('Sin implosión para este artículo:', err);
        this.implosionItems.set([]);
        this.loadingImplosion.set(false);
      },
    });
  }

  private aplanarExplosion(nodo: ExplosionNodoResponse, nivel = 0): BomFlatItem[] {
    const resultado: BomFlatItem[] = [];
    const tieneHijos = Boolean(nodo.componentes && nodo.componentes.length > 0);

    resultado.push({
      id: nodo.idArticulo,
      nivel: nodo.nivel ?? nivel,
      codigo: nodo.codigo,
      descripcion: nodo.descripcion,
      cantidad: nodo.cantidadPorUnidad ?? 1,
      cantidadAcumulada: nodo.cantidadRequeridaAcumulada,
      unidad: nodo.unidadMedida || 'u',
      tipo: nivel === 0 ? 'PRODUCTO_TERMINADO' : tieneHijos ? 'SUBENSAMBLE' : 'MATERIA_PRIMA',
      merma: nodo.merma,
      leadTime: nodo.leadTime,
      hasChildren: tieneHijos,
      expanded: true,
    });

    if (nodo.componentes) {
      for (const hijo of nodo.componentes) {
        resultado.push(...this.aplanarExplosion(hijo, (nodo.nivel ?? nivel) + 1));
      }
    }

    return resultado;
  }

  componentesDisponiblesPara(idPadre: number | null): Articulo[] {
    return this.todosLosArticulos().filter((a) => a.id !== idPadre && a.activo !== false);
  }

  onArticuloPadreChange(): void {
    const disponibles = this.componentesDisponiblesPara(this.formIdArticuloPadre);
    const primerId = disponibles[0]?.id ?? null;

    for (const linea of this.formLineas) {
      if (linea.idComponente === this.formIdArticuloPadre) {
        linea.idComponente = primerId;
      }
    }
  }

  abrirModalCrear(): void {
    this.isEditingBom.set(false);
    this.editingBomId.set(null);
    const actual = this.selectedArticulo();
    const padres = this.articulosPadresDisponibles();

    if (
      actual &&
      (actual.tipo === 'PRODUCTO_TERMINADO' ||
        actual.tipo === 'SUBENSAMBLE' ||
        actual.origen === 'FABRICADO')
    ) {
      this.formIdArticuloPadre = actual.id ?? padres[0]?.id ?? null;
    } else {
      this.formIdArticuloPadre = padres[0]?.id ?? null;
    }

    this.formFecha = new Date().toISOString().substring(0, 10);
    this.formEstado = 'ACTIVO';

    const disponibles = this.componentesDisponiblesPara(this.formIdArticuloPadre);
    this.formLineas = [{ idComponente: disponibles[0]?.id ?? null, cantidad: 1, merma: 0 }];
    this.showModal.set(true);
  }

  abrirModalEditar(): void {
    const bom = this.selectedBom();
    if (!bom) {
      alert('Este artículo no tiene una BOM registrada. Use "Nueva BOM" para crearla.');
      return;
    }

    this.isEditingBom.set(true);
    this.editingBomId.set(bom.id);
    this.formIdArticuloPadre = bom.idArticulo;
    this.formFecha = bom.fecha?.substring(0, 10) || new Date().toISOString().substring(0, 10);
    this.formEstado = bom.estado;
    this.formLineas =
      bom.componentes?.length > 0
        ? bom.componentes.map((c) => ({
            idComponente: c.idComponente,
            cantidad: c.cantidad,
            merma: c.merma ?? 0,
          }))
        : [{ idComponente: null, cantidad: 1, merma: 0 }];

    this.showModal.set(true);
  }

  cerrarModal(): void {
    this.showModal.set(false);
  }

  limpiarFormulario(): void {
    this.formIdArticuloPadre = null;
    this.formFecha = new Date().toISOString().substring(0, 10);
    this.formEstado = 'ACTIVO';
    this.formLineas = [];
    this.isEditingBom.set(false);
    this.editingBomId.set(null);
  }

  agregarLinea(): void {
    const disponibles = this.componentesDisponiblesPara(this.formIdArticuloPadre);
    const usados = new Set(this.formLineas.map((l) => l.idComponente));
    const siguienteNoUsado = disponibles.find((d) => !usados.has(d.id));
    this.formLineas.push({
      idComponente: siguienteNoUsado?.id ?? disponibles[0]?.id ?? null,
      cantidad: 1,
      merma: 0,
    });
  }

  eliminarLinea(index: number): void {
    this.formLineas.splice(index, 1);
  }

  private normalizarEstado(estado: EstadoBom): EstadoBom {
    if (estado === 'BORRADOR') return 'BORRADOR';
    if (estado === 'INACTIVO') return 'INACTIVO';
    return 'ACTIVO';
  }

  private validarFormulario(): BomDetalleRequest[] | null {
    if (!this.formIdArticuloPadre) {
      alert('Seleccione un artículo padre (Producto terminado o Subensamble).');
      return null;
    }

    if (this.formLineas.length === 0) {
      alert('Debe agregar al menos 1 componente en la lista de materiales.');
      return null;
    }

    const vistos = new Set<number>();
    const componentes: BomDetalleRequest[] = [];

    for (let i = 0; i < this.formLineas.length; i++) {
      const linea = this.formLineas[i];

      if (!linea.idComponente) {
        alert(`Seleccione el componente en la fila ${i + 1}.`);
        return null;
      }

      const idCompNum = Number(linea.idComponente);
      if (idCompNum === Number(this.formIdArticuloPadre)) {
        alert(`Un artículo no puede ser componente de sí mismo (Fila ${i + 1}).`);
        return null;
      }

      if (vistos.has(idCompNum)) {
        alert(`El componente de la fila ${i + 1} está repetido.`);
        return null;
      }
      vistos.add(idCompNum);

      if (!linea.cantidad || Number(linea.cantidad) <= 0) {
        alert(`La cantidad en la fila ${i + 1} debe ser mayor a 0.`);
        return null;
      }

      componentes.push({
        idComponente: idCompNum,
        cantidad: Math.max(0.0001, Number(linea.cantidad) || 1),
        merma: Math.min(99.99, Math.max(0.0, Number(linea.merma) || 0.0)),
      });
    }

    return componentes;
  }

  guardarBom(): void {
    const componentes = this.validarFormulario();
    if (!componentes) return;

    this.savingBom.set(true);
    const estadoBackend = this.normalizarEstado(this.formEstado);

    if (this.isEditingBom() && this.editingBomId()) {
      const payload: UpdateBomRequest = {
        fecha: this.formFecha || new Date().toISOString().substring(0, 10),
        estado: estadoBackend,
        componentes,
      };

      this.bomService.updateBom(this.editingBomId()!, payload).subscribe({
        next: (bom) => {
          this.savingBom.set(false);
          this.cerrarModal();
          this.limpiarFormulario();
          this.selectedBom.set(bom);
          this.flashSuccess('BOM actualizada correctamente.');
          const padre = this.todosLosArticulos().find((a) => a.id === bom.idArticulo);
          if (padre) this.seleccionarArticulo(padre);
        },
        error: (err) => {
          console.error('Error al actualizar BOM:', err);
          alert(err.error?.message || err.error?.detail || 'Error al actualizar la BOM.');
          this.savingBom.set(false);
        },
      });
      return;
    }

    const payload: CreateBomRequest = {
      idArticulo: Number(this.formIdArticuloPadre),
      fecha: this.formFecha || new Date().toISOString().substring(0, 10),
      estado: estadoBackend,
      componentes,
    };

    this.bomService.createBom(payload).subscribe({
      next: (bomCreada) => {
        this.savingBom.set(false);
        this.cerrarModal();
        this.limpiarFormulario();
        this.selectedBom.set(bomCreada);
        this.flashSuccess('BOM registrada exitosamente.');

        const padreArt = this.todosLosArticulos().find((a) => a.id === payload.idArticulo);
        if (padreArt) {
          this.seleccionarArticulo(padreArt);
        } else if (this.selectedArticulo()) {
          this.seleccionarArticulo(this.selectedArticulo()!);
        }
      },
      error: (err) => {
        console.error('Error backend al guardar BOM:', err);
        alert(
          'Error al registrar la BOM: ' +
            (err.error?.message || err.error?.detail || 'Error 400 en los datos enviados.'),
        );
        this.savingBom.set(false);
      },
    });
  }

  /** Compatibilidad con el submit del modal existente */
  guardarNuevaBom(): void {
    this.guardarBom();
  }

  desactivarBom(): void {
    const bom = this.selectedBom();
    if (!bom) {
      alert('No hay BOM seleccionada para desactivar.');
      return;
    }

    if (!confirm(`¿Desactivar la BOM #${bom.id} de ${bom.codigoArticulo}?`)) {
      return;
    }

    this.bomService.disableBom(bom.id).subscribe({
      next: () => {
        this.flashSuccess(`BOM #${bom.id} desactivada.`);
        const art = this.selectedArticulo();
        if (art) this.seleccionarArticulo(art);
      },
      error: (err) => {
        alert(err.error?.message || 'No se pudo desactivar la BOM.');
      },
    });
  }

  getBadgeTipoClass(tipo: string): string {
    switch (tipo?.toUpperCase()) {
      case 'PRODUCTO_TERMINADO':
        return 'bg-blue-50 text-blue-700 border-blue-200';
      case 'SUBENSAMBLE':
        return 'bg-purple-50 text-purple-700 border-purple-200';
      case 'MATERIA_PRIMA':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'INSUMO':
      case 'COMPONENTE':
        return 'bg-slate-100 text-slate-700 border-slate-200';
      default:
        return 'bg-slate-50 text-slate-600 border-slate-200';
    }
  }

  formatTipoLabel(tipo: string): string {
    switch (tipo?.toUpperCase()) {
      case 'PRODUCTO_TERMINADO':
        return 'Producto terminado';
      case 'SUBENSAMBLE':
        return 'Subensamble';
      case 'MATERIA_PRIMA':
        return 'Materia prima';
      case 'INSUMO':
        return 'Insumo';
      case 'COMPONENTE':
        return 'Componente';
      default:
        return tipo || 'Componente';
    }
  }

  formatEstadoBom(estado: EstadoBom | string | null | undefined): string {
    switch (estado) {
      case 'ACTIVO':
        return 'Activo';
      case 'BORRADOR':
        return 'Borrador';
      case 'INACTIVO':
        return 'Inactivo';
      default:
        return estado || '—';
    }
  }

  exportarPdf(): void {
    window.print();
  }

  exportarExcel(): void {
    const items = this.flatItems();
    if (items.length === 0) return;

    let csv = 'Nivel,Código,Descripción,Cantidad,CantidadAcumulada,Unidad,Merma,Tipo\n';
    for (const item of items) {
      csv += `${item.nivel},"${item.codigo}","${item.descripcion}",${item.cantidad},${item.cantidadAcumulada ?? ''},"${item.unidad}",${item.merma ?? 0},"${item.tipo}"\n`;
    }

    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.setAttribute('download', `BOM_${this.selectedArticulo()?.codigo || 'export'}.csv`);
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
  }
}
