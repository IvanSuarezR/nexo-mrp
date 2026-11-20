import { CommonModule, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ConfirmationService, MessageService, TreeNode } from 'primeng/api';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { DialogModule } from 'primeng/dialog';
import { MessageModule } from 'primeng/message';
import { PaginatorModule, PaginatorState } from 'primeng/paginator';
import { SelectModule } from 'primeng/select';
import { SkeletonModule } from 'primeng/skeleton';
import { TagModule } from 'primeng/tag';
import { ToastModule } from 'primeng/toast';
import { TooltipModule } from 'primeng/tooltip';
import { TreeTableModule } from 'primeng/treetable';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { Articulo } from '@shared/models/articulo.models';
import { ArticulosService } from '../../articulos/services/articulos.service';
import {
  EstadoBom,
  ExplosionNodoResponse,
  ImplosionItemResponse,
} from '@shared/models/explosion.model';
import {
  BomDetalleRequest,
  BomResponse,
  CreateBomRequest,
  UpdateBomRequest,
} from '../models/bom.model';
import { BomService } from '../services/bom.service';

export interface BomLineaForm {
  idComponente: number | null;
  cantidad: number;
  merma: number;
}

interface SelectOption<T = string | number> {
  label: string;
  value: T;
}

@Component({
  selector: 'app-bom',
  standalone: true,
  imports: [
    CommonModule,
    DecimalPipe,
    FormsModule,
    SelectModule,
    DialogModule,
    ConfirmDialogModule,
    ToastModule,
    PaginatorModule,
    TreeTableModule,
    TooltipModule,
    SkeletonModule,
    MessageModule,
    TagModule,
  ],
  templateUrl: './bom.html',
})
export class Bom implements OnInit {
  private readonly bomService = inject(BomService);
  private readonly articulosService = inject(ArticulosService);
  private readonly auth = inject(AuthService);
  private readonly messageService = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);

  // Permisos granulares
  readonly canCrear = computed(() => this.auth.hasPermission(Permissions.BOM_CREAR));
  readonly canEditar = computed(() => this.auth.hasPermission(Permissions.BOM_EDITAR));
  readonly canDesactivar = computed(() => this.auth.hasPermission(Permissions.BOM_DESACTIVAR));
  readonly canConsultar = computed(() => this.auth.hasPermission(Permissions.BOM_CONSULTAR));

  // Estado de datos principales
  readonly boms = signal<BomResponse[]>([]);
  readonly todosLosArticulos = signal<Articulo[]>([]);
  readonly selectedBom = signal<BomResponse | null>(null);

  // Estados de Bloque 2 (Explosión e Implosión)
  readonly explosionRoot = signal<ExplosionNodoResponse | null>(null);
  readonly explosionTreeNodes = signal<TreeNode[]>([]);
  readonly implosionItems = signal<ImplosionItemResponse[]>([]);
  readonly vistaActiva = signal<'explosion' | 'implosion'>('explosion');

  // Estados de carga
  readonly loadingList = signal<boolean>(false);
  readonly loadingExplosion = signal<boolean>(false);
  readonly loadingImplosion = signal<boolean>(false);
  readonly saving = signal<boolean>(false);

  // Estados de error independientes por bloque
  readonly errorList = signal<string | null>(null);
  readonly errorExplosion = signal<string | null>(null);
  readonly errorImplosion = signal<string | null>(null);

  // Filtros de búsqueda (Bloque 1)
  readonly filtroTextoInput = signal<string>('');
  readonly filtroEstadoInput = signal<string>('');
  readonly appliedSearch = signal<string>('');
  readonly appliedStatus = signal<string>('');

  // Paginación (Bloque 1)
  readonly first = signal<number>(0);
  readonly rows = signal<number>(10);

  // Opciones de filtro de estado
  readonly opcionesEstadoFiltro: SelectOption<string>[] = [
    { label: 'Todos los estados', value: '' },
    { label: 'Activa', value: 'ACTIVO' },
    { label: 'Inactiva', value: 'INACTIVO' },
    { label: 'Borrador', value: 'BORRADOR' },
    { label: 'Programada', value: 'PROGRAMADA' },
  ];

  // Opciones de formulario
  readonly opcionesEstadoForm: SelectOption<EstadoBom>[] = [
    { label: 'Activo', value: 'ACTIVO' },
    { label: 'Inactivo', value: 'INACTIVO' },
    { label: 'Borrador', value: 'BORRADOR' },
  ];

  // Modal Crear / Editar
  readonly showModal = signal<boolean>(false);
  readonly isEditing = signal<boolean>(false);
  readonly editingBomId = signal<number | null>(null);

  formIdArticuloPadre: number | null = null;
  formFecha: string = new Date().toISOString().substring(0, 10);
  formEstado: EstadoBom = 'ACTIVO';
  formLineas: BomLineaForm[] = [];

  // Opciones calculadas de artículos padre disponibles
  readonly articulosPadresOptions = computed<SelectOption<number>[]>(() => {
    return this.todosLosArticulos()
      .filter((a) => a.activo !== false)
      .map((a) => ({
        label: `${a.codigo} - ${a.descripcion}`,
        value: a.id,
      }));
  });

  // Lista filtrada en frontend
  readonly bomsFiltradas = computed<BomResponse[]>(() => {
    const q = this.appliedSearch().toLowerCase().trim();
    const st = this.appliedStatus();

    return this.boms().filter((item) => {
      const matchQ =
        !q ||
        (item.codigoArticulo && item.codigoArticulo.toLowerCase().includes(q)) ||
        (item.descripcionArticulo && item.descripcionArticulo.toLowerCase().includes(q));

      const matchEstado = !st || item.estado === st;

      return matchQ && matchEstado;
    });
  });

  // Lista paginada para la tabla
  readonly bomsPaginadas = computed<BomResponse[]>(() => {
    const list = this.bomsFiltradas();
    const start = this.first();
    const end = start + this.rows();
    return list.slice(start, end);
  });

  // Niveles calculados para el Bloque 3
  readonly nivelesEstructura = computed<number>(() => {
    return this.calcularProfundidad(this.explosionRoot());
  });

  ngOnInit(): void {
    this.cargarListado();
    this.cargarCatalogoArticulos();
  }

  // --- Carga de datos ---
  cargarListado(): void {
    this.loadingList.set(true);
    this.errorList.set(null);

    this.bomService.listBoms().subscribe({
      next: (data) => {
        const sorted = (data ?? []).sort((a, b) => b.id - a.id);
        this.boms.set(sorted);
        this.loadingList.set(false);

        // Si hay una estructura previamente seleccionada, actualizarla con los datos frescos
        const actual = this.selectedBom();
        if (actual) {
          const fresca = sorted.find((b) => b.id === actual.id);
          if (fresca) {
            this.seleccionarBom(fresca, false);
          } else if (sorted.length > 0) {
            this.seleccionarBom(sorted[0], true);
          } else {
            this.selectedBom.set(null);
          }
        } else if (sorted.length > 0) {
          // Seleccionar la primera por defecto para visualización inmediata
          this.seleccionarBom(sorted[0], true);
        }
      },
      error: (err) => {
        this.loadingList.set(false);
        this.errorList.set(this.backendMessage(err, 'No se pudo cargar el listado de estructuras BOM.'));
      },
    });
  }

  cargarCatalogoArticulos(): void {
    this.articulosService.getArticulos().subscribe({
      next: (articulos) => {
        this.todosLosArticulos.set(articulos ?? []);
      },
      error: (err) => {
        console.warn('Error al cargar artículos para el selector de BOM:', err);
      },
    });
  }

  // --- Filtros y Paginación (Bloque 1) ---
  aplicarFiltros(): void {
    this.appliedSearch.set(this.filtroTextoInput().trim());
    this.appliedStatus.set(this.filtroEstadoInput());
    this.first.set(0);
  }

  limpiarFiltros(): void {
    this.filtroTextoInput.set('');
    this.filtroEstadoInput.set('');
    this.appliedSearch.set('');
    this.appliedStatus.set('');
    this.first.set(0);
  }

  onPageChange(event: PaginatorState): void {
    this.first.set(event.first ?? 0);
    this.rows.set(event.rows ?? 10);
  }

  // --- Selección de estructura y carga de Bloque 2 ---
  seleccionarBom(bom: BomResponse, reloadViews = true): void {
    this.selectedBom.set(bom);
    if (!bom?.idArticulo) {
      this.explosionRoot.set(null);
      this.explosionTreeNodes.set([]);
      this.implosionItems.set([]);
      return;
    }

    if (reloadViews) {
      this.cargarExplosion(bom.idArticulo);
      this.cargarImplosion(bom.idArticulo);
    }
  }

  setVistaActiva(vista: 'explosion' | 'implosion'): void {
    this.vistaActiva.set(vista);
    const bom = this.selectedBom();
    if (bom?.idArticulo) {
      if (vista === 'explosion' && this.explosionTreeNodes().length === 0 && !this.loadingExplosion()) {
        this.cargarExplosion(bom.idArticulo);
      } else if (vista === 'implosion' && this.implosionItems().length === 0 && !this.loadingImplosion()) {
        this.cargarImplosion(bom.idArticulo);
      }
    }
  }

  cargarExplosion(articuloId: number): void {
    this.loadingExplosion.set(true);
    this.errorExplosion.set(null);

    this.bomService.getExplosion(articuloId).subscribe({
      next: (nodo) => {
        this.explosionRoot.set(nodo);
        if (nodo) {
          // Mostrar artículo padre como primera fila (raíz) expandida por defecto con jerarquía completa
          const tree = [this.nodoToTreeNode(nodo, true)];
          this.explosionTreeNodes.set(tree);
        } else {
          this.explosionTreeNodes.set([]);
        }
        this.loadingExplosion.set(false);
      },
      error: (err) => {
        this.loadingExplosion.set(false);
        this.errorExplosion.set(
          this.backendMessage(err, 'No se pudo obtener la explosión multinivel del artículo.'),
        );
      },
    });
  }

  cargarImplosion(articuloId: number): void {
    this.loadingImplosion.set(true);
    this.errorImplosion.set(null);

    this.bomService.getImplosion(articuloId).subscribe({
      next: (items) => {
        this.implosionItems.set(items ?? []);
        this.loadingImplosion.set(false);
      },
      error: (err) => {
        this.loadingImplosion.set(false);
        this.errorImplosion.set(
          this.backendMessage(err, 'No se pudo consultar dónde se utiliza este artículo.'),
        );
      },
    });
  }

  reintentarDetalle(): void {
    const bom = this.selectedBom();
    if (!bom?.idArticulo) return;
    if (this.vistaActiva() === 'explosion') {
      this.cargarExplosion(bom.idArticulo);
    } else {
      this.cargarImplosion(bom.idArticulo);
    }
  }

  // --- Modales Crear / Editar (PrimeNG Dialog) ---
  abrirModalCrear(): void {
    this.isEditing.set(false);
    this.editingBomId.set(null);

    const actual = this.selectedBom();
    const padres = this.articulosPadresOptions();
    this.formIdArticuloPadre = actual?.idArticulo ?? (padres[0]?.value ?? null);
    this.formFecha = new Date().toISOString().substring(0, 10);
    this.formEstado = 'ACTIVO';

    const disponibles = this.componentesDisponiblesPara();
    this.formLineas = [
      {
        idComponente: disponibles[0]?.value ?? null,
        cantidad: 1,
        merma: 0,
      },
    ];

    this.showModal.set(true);
  }

  abrirModalEditar(bom: BomResponse): void {
    this.isEditing.set(true);
    this.editingBomId.set(bom.id);
    this.formIdArticuloPadre = bom.idArticulo;
    this.formFecha = bom.fecha ? bom.fecha.substring(0, 10) : new Date().toISOString().substring(0, 10);
    this.formEstado = bom.estado;

    if (bom.componentes && bom.componentes.length > 0) {
      this.formLineas = bom.componentes.map((c) => ({
        idComponente: c.idComponente,
        cantidad: c.cantidad,
        merma: c.merma ?? 0,
      }));
    } else {
      const disponibles = this.componentesDisponiblesPara();
      this.formLineas = [
        {
          idComponente: disponibles[0]?.value ?? null,
          cantidad: 1,
          merma: 0,
        },
      ];
    }

    this.showModal.set(true);
  }

  cerrarModal(): void {
    this.showModal.set(false);
    this.formLineas = [];
    this.editingBomId.set(null);
  }

  componentesDisponiblesPara(): SelectOption<number>[] {
    const idPadre = this.formIdArticuloPadre;
    return this.todosLosArticulos()
      .filter((a) => a.activo !== false && a.id !== idPadre)
      .map((a) => ({
        label: `${a.codigo} - ${a.descripcion} (${a.simboloUnidad || 'u'})`,
        value: a.id,
      }));
  }

  agregarLinea(): void {
    const disponibles = this.componentesDisponiblesPara();
    const usados = new Set(this.formLineas.map((l) => l.idComponente));
    const siguienteNoUsado = disponibles.find((d) => !usados.has(d.value));

    this.formLineas.push({
      idComponente: siguienteNoUsado?.value ?? disponibles[0]?.value ?? null,
      cantidad: 1,
      merma: 0,
    });
  }

  eliminarLinea(index: number): void {
    if (this.formLineas.length <= 1) {
      this.messageService.add({
        severity: 'warn',
        summary: 'Componente requerido',
        detail: 'La estructura debe tener al menos una línea de componente.',
      });
      return;
    }
    this.formLineas.splice(index, 1);
  }

  guardarEstructura(): void {
    if (this.saving()) return;

    const componentes = this.validarFormulario();
    if (!componentes) return;

    this.saving.set(true);
    const fechaIso = this.formatDateToIso(this.formFecha);

    if (this.isEditing() && this.editingBomId()) {
      const payload: UpdateBomRequest = {
        fecha: fechaIso,
        estado: this.formEstado,
        componentes,
      };

      this.bomService.updateBom(this.editingBomId()!, payload).subscribe({
        next: (bomActualizada) => {
          this.saving.set(false);
          this.cerrarModal();
          this.messageService.add({
            severity: 'success',
            summary: 'Estructura actualizada',
            detail: `Estructura de ${bomActualizada.codigoArticulo} guardada exitosamente.`,
          });
          this.cargarListado();
          this.seleccionarBom(bomActualizada, true);
        },
        error: (err) => {
          this.saving.set(false);
          this.messageService.add({
            severity: 'error',
            summary: 'Error al actualizar',
            detail: this.backendMessage(err, 'No se pudo actualizar la estructura BOM.'),
            life: 6000,
          });
        },
      });
      return;
    }

    const payload: CreateBomRequest = {
      idArticulo: Number(this.formIdArticuloPadre),
      fecha: fechaIso,
      estado: this.formEstado,
      componentes,
    };

    this.bomService.createBom(payload).subscribe({
      next: (bomCreada) => {
        this.saving.set(false);
        this.cerrarModal();
        this.messageService.add({
          severity: 'success',
          summary: 'Estructura creada',
          detail: `Estructura para ${bomCreada.codigoArticulo} creada con éxito.`,
        });
        this.cargarListado();
        this.seleccionarBom(bomCreada, true);
      },
      error: (err) => {
        this.saving.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'Error al crear estructura',
          detail: this.backendMessage(err, 'No se pudo registrar la estructura BOM.'),
          life: 6000,
        });
      },
    });
  }

  // --- Desactivar / Eliminar (PrimeNG ConfirmDialog) ---
  confirmarDesactivar(bom: BomResponse): void {
    this.confirmationService.confirm({
      header: 'Desactivar estructura',
      message: `¿Estás seguro de que deseas desactivar la estructura del artículo ${bom.codigoArticulo} (${bom.descripcionArticulo})?`,
      icon: 'pi pi-exclamation-triangle',
      acceptButtonProps: {
        label: 'Desactivar',
        severity: 'danger',
      },
      rejectButtonProps: {
        label: 'Cancelar',
        severity: 'secondary',
        outlined: true,
      },
      accept: () => {
        this.bomService.disableBom(bom.id).subscribe({
          next: () => {
            this.messageService.add({
              severity: 'success',
              summary: 'Estructura desactivada',
              detail: `La estructura de ${bom.codigoArticulo} ha sido desactivada.`,
            });
            this.cargarListado();
            if (this.selectedBom()?.id === bom.id) {
              const actualizada = { ...bom, estado: 'INACTIVO' as EstadoBom };
              this.seleccionarBom(actualizada, false);
            }
          },
          error: (err) => {
            this.messageService.add({
              severity: 'error',
              summary: 'No se pudo desactivar',
              detail: this.backendMessage(err, 'Error al desactivar la estructura BOM.'),
              life: 6000,
            });
          },
        });
      },
    });
  }

  // --- Exportaciones ---
  exportarPdf(): void {
    window.print();
  }

  exportarExcel(): void {
    const root = this.explosionRoot();
    const bom = this.selectedBom();
    if (!root && !bom) {
      this.messageService.add({
        severity: 'warn',
        summary: 'Exportación',
        detail: 'No hay una estructura seleccionada para exportar.',
      });
      return;
    }

    let csv = 'Nivel,Código,Descripción,Cantidad,Merma %,Unidad\n';

    if (root) {
      const filas: {
        nivel: number;
        codigo: string;
        descripcion: string;
        cantidad: number;
        merma: number;
        unidad: string;
      }[] = [];

      const recorrer = (nodo: ExplosionNodoResponse) => {
        filas.push({
          nivel: nodo.nivel,
          codigo: nodo.codigo,
          descripcion: nodo.descripcion,
          cantidad: nodo.cantidadPorUnidad,
          merma: nodo.merma ?? 0,
          unidad: nodo.unidadMedida || 'u',
        });
        if (nodo.componentes) {
          for (const h of nodo.componentes) {
            recorrer(h);
          }
        }
      };
      recorrer(root);

      for (const f of filas) {
        csv += `${f.nivel},"${f.codigo}","${(f.descripcion || '').replace(/"/g, '""')}",${f.cantidad},${f.merma},"${f.unidad}"\n`;
      }
    } else if (bom && bom.componentes) {
      csv += `0,"${bom.codigoArticulo}","${(bom.descripcionArticulo || '').replace(/"/g, '""')}",1,0,"u"\n`;
      for (const c of bom.componentes) {
        csv += `1,"${c.codigoComponente}","${(c.descripcionComponente || '').replace(/"/g, '""')}",${c.cantidad},${c.merma ?? 0},"${c.unidadMedidaComponente || 'u'}"\n`;
      }
    }

    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.setAttribute('download', `BOM_${bom?.codigoArticulo || 'export'}.csv`);
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
  }

  // --- Utilidades de validación y transformación ---
  private validarFormulario(): BomDetalleRequest[] | null {
    if (!this.formIdArticuloPadre) {
      this.messageService.add({
        severity: 'warn',
        summary: 'Artículo requerido',
        detail: 'Debes seleccionar el artículo padre de la estructura.',
      });
      return null;
    }

    if (!this.formLineas || this.formLineas.length === 0) {
      this.messageService.add({
        severity: 'warn',
        summary: 'Componentes requeridos',
        detail: 'Debes agregar al menos una línea de componente a la estructura.',
      });
      return null;
    }

    const vistos = new Set<number>();
    const componentes: BomDetalleRequest[] = [];

    for (let i = 0; i < this.formLineas.length; i++) {
      const l = this.formLineas[i];

      if (!l.idComponente) {
        this.messageService.add({
          severity: 'warn',
          summary: 'Componente no seleccionado',
          detail: `Fila ${i + 1}: Selecciona el artículo componente.`,
        });
        return null;
      }

      const idComp = Number(l.idComponente);
      if (idComp === Number(this.formIdArticuloPadre)) {
        this.messageService.add({
          severity: 'warn',
          summary: 'Componente inválido',
          detail: `Fila ${i + 1}: Un artículo no puede ser componente de sí mismo.`,
        });
        return null;
      }

      if (vistos.has(idComp)) {
        this.messageService.add({
          severity: 'warn',
          summary: 'Componente duplicado',
          detail: `Fila ${i + 1}: El componente está repetido en la lista de materiales.`,
        });
        return null;
      }
      vistos.add(idComp);

      const cant = Number(l.cantidad);
      if (isNaN(cant) || cant <= 0) {
        this.messageService.add({
          severity: 'warn',
          summary: 'Cantidad inválida',
          detail: `Fila ${i + 1}: La cantidad debe ser mayor a 0.`,
        });
        return null;
      }

      const merma = Number(l.merma ?? 0);
      if (isNaN(merma) || merma < 0 || merma > 99.99) {
        this.messageService.add({
          severity: 'warn',
          summary: 'Merma inválida',
          detail: `Fila ${i + 1}: El porcentaje de merma debe estar entre 0% y 99.99%.`,
        });
        return null;
      }

      componentes.push({
        idComponente: idComp,
        cantidad: cant,
        merma: merma,
      });
    }

    return componentes;
  }

  getIconoArticulo(idArticulo: number, tieneHijos = false): string {
    const art = this.todosLosArticulos().find((a) => a.id === idArticulo);
    if (art) {
      if (art.tipo === 'PRODUCTO_TERMINADO' || art.tipo === 'SUBENSAMBLE') {
        return 'pi pi-box text-brand';
      }
      if (art.tipo === 'MATERIA_PRIMA' || art.tipo === 'COMPONENTE') {
        return 'pi pi-circle text-ink';
      }
    }
    return tieneHijos ? 'pi pi-box text-brand' : 'pi pi-circle text-ink';
  }

  private nodoToTreeNode(nodo: ExplosionNodoResponse, expandir = true): TreeNode {
    const hijos = (nodo.componentes || []).map((c) => this.nodoToTreeNode(c, true));
    const tieneHijos = hijos.length > 0;
    const esRaiz = nodo.nivel === 0;

    return {
      data: {
        idArticulo: nodo.idArticulo,
        codigo: nodo.codigo,
        descripcion: nodo.descripcion,
        unidadMedida: nodo.unidadMedida,
        cantidadPorUnidad: nodo.cantidadPorUnidad ?? 1,
        merma: nodo.merma ?? 0,
        cantidadRequeridaAcumulada: nodo.cantidadRequeridaAcumulada,
        leadTime: nodo.leadTime,
        nivel: nodo.nivel,
        tieneHijos,
        esRaiz,
      },
      expanded: expandir,
      leaf: !tieneHijos,
      children: hijos,
    };
  }

  private calcularProfundidad(nodo: ExplosionNodoResponse | null): number {
    if (!nodo) return 0;
    if (!nodo.componentes || nodo.componentes.length === 0) return 1;
    return 1 + Math.max(...nodo.componentes.map((c) => this.calcularProfundidad(c)));
  }

  formatDisplayDate(iso: string | null | undefined): string {
    if (!iso) return '—';
    const parts = iso.substring(0, 10).split('-');
    if (parts.length === 3) {
      return `${parts[2]}/${parts[1]}/${parts[0]}`;
    }
    return iso;
  }

  private parseDateString(iso: string | null | undefined): Date {
    if (!iso) return new Date();
    const parts = iso.substring(0, 10).split('-');
    if (parts.length === 3) {
      return new Date(Number(parts[0]), Number(parts[1]) - 1, Number(parts[2]));
    }
    return new Date(iso);
  }

  private formatDateToIso(d: Date | string | null | undefined): string {
    if (!d) return new Date().toISOString().substring(0, 10);
    if (typeof d === 'string') return d.substring(0, 10);
    const year = d.getFullYear();
    const month = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    return `${year}-${month}-${day}`;
  }

  // --- HU-09: versiones ---
  readonly versionDialogo = signal<{ modo: 'nueva' | 'activar'; bom: BomResponse } | null>(null);
  readonly guardandoVersion = signal(false);
  notaVersion = '';
  vigenteDesde = this.hoyIso();

  private hoyIso(): string {
    const d = new Date();
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  }

  vigencia(bom: BomResponse): string {
    if (bom.estado === 'BORRADOR') return 'En preparación';
    const desde = bom.vigenteDesde ?? (bom.estado === 'ACTIVO' ? bom.fecha : null);
    if (!desde) return '—';
    const hasta = bom.vigenteHasta ? ` al ${this.formatDisplayDate(bom.vigenteHasta)}` : '';
    return `Desde ${this.formatDisplayDate(desde)}${hasta}`;
  }

  maxVersion(bom: BomResponse): number {
    return Math.max(...this.boms().filter((b) => b.idArticulo === bom.idArticulo).map((b) => b.version ?? 1));
  }

  abrirNuevaVersion(bom: BomResponse): void {
    this.notaVersion = '';
    this.versionDialogo.set({ modo: 'nueva', bom });
  }

  abrirActivar(bom: BomResponse): void {
    this.vigenteDesde = this.hoyIso();
    this.versionDialogo.set({ modo: 'activar', bom });
  }

  confirmarVersion(): void {
    const v = this.versionDialogo();
    if (!v) return;
    this.guardandoVersion.set(true);
    const peticion = v.modo === 'nueva'
      ? this.bomService.nuevaVersion(v.bom.id, this.notaVersion.trim() || null)
      : this.bomService.activarVersion(v.bom.id, this.vigenteDesde || this.hoyIso());
    peticion.subscribe({
      next: (r) => {
        this.guardandoVersion.set(false);
        this.versionDialogo.set(null);
        this.messageService.add({
          severity: 'success',
          summary: v.modo === 'nueva' ? `Versión ${r.version} creada` : r.estado === 'PROGRAMADA' ? 'Versión programada' : 'Versión activa',
          detail: v.modo === 'nueva'
            ? `${r.codigoArticulo}: edítala y actívala cuando esté lista.`
            : `${r.codigoArticulo} v${r.version} ${this.vigencia(r).toLowerCase()}.`,
        });
        this.cargarListado();
        this.seleccionarBom(r, false);
      },
      error: (err) => {
        this.guardandoVersion.set(false);
        this.messageService.add({ severity: 'error', summary: 'No se pudo', detail: this.backendMessage(err, 'Inténtalo de nuevo.'), life: 6000 });
      },
    });
  }

  getEstadoSeverity(estado: EstadoBom | string | null | undefined): 'success' | 'secondary' | 'warn' | 'danger' | 'info' {
    switch (estado) {
      case 'PROGRAMADA':
        return 'info';
      case 'ACTIVO':
        return 'success';
      case 'INACTIVO':
        return 'secondary';
      case 'BORRADOR':
        return 'warn';
      default:
        return 'secondary';
    }
  }

  getEstadoLabel(estado: EstadoBom | string | null | undefined): string {
    switch (estado) {
      case 'ACTIVO':
        return 'Activa';
      case 'INACTIVO':
        return 'Inactiva';
      case 'BORRADOR':
        return 'Borrador';
      case 'PROGRAMADA':
        return 'Programada';
      default:
        return estado || '—';
    }
  }

  private backendMessage(err: unknown, fallback: string): string {
    const http = err as HttpErrorResponse;
    if (http?.status === 0) return 'No se pudo conectar con el servidor. Revisa tu conexión e inténtalo de nuevo.';
    if (http?.status === 403) return 'No tienes permisos para realizar esta acción.';
    const body = http?.error as { message?: string; detail?: string; details?: string[] } | null;
    if (body?.message) {
      const details = body?.details?.length ? ` (${body.details.join('; ')})` : '';
      return body.message + details;
    }
    if (body?.detail) {
      return body.detail;
    }
    return fallback;
  }
}
