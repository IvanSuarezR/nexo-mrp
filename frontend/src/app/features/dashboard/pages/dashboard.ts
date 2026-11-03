import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  OnInit,
  signal,
  WritableSignal,
} from '@angular/core';
import { MessageService } from 'primeng/api';
import { AuthService } from '@core/auth/auth.service';
import { rolLabel } from '@core/permissions/role.model';
import { Permissions } from '@core/permissions/permission.constants';
import { UsuariosService } from '../../administracion/usuarios/services/usuarios.service';
import { ArticulosService } from '../../catalogo/articulos/services/articulos.service';
import { MovimientosService } from '../../inventario/saldos/services/movimientos.service';
import { SaldosInventarioService } from '../../inventario/saldos/services/saldos-inventario.service';
import { UsuarioResponse } from '@shared/models/usuario.model';
import { ArticuloResponse } from '@shared/models/articulo.models';
import { Movimiento } from '@shared/models/movimiento.model';
import { SaldoInventario } from '@shared/models/saldos-inventario.model';
import { forkJoin, map, of, switchMap } from 'rxjs';
import { AlmacenesService } from '../../inventario/almacenes/services/almacenes.service';
import { KpiCard } from '../components/kpi-card/kpi-card';
import { MovimientosChart } from '../components/movimientos-chart/movimientos-chart';
import { RolesChart } from '../components/roles-chart/roles-chart';
import { RecentUsers } from '../components/recent-users/recent-users';
import { RecentActivity } from '../components/recent-activity/recent-activity';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [
    CommonModule,
    KpiCard,
    MovimientosChart,
    RolesChart,
    RecentUsers,
    RecentActivity,
  ],
  templateUrl: './dashboard.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Dashboard implements OnInit {
  protected readonly auth = inject(AuthService);
  protected readonly rolActual = computed(() => rolLabel(this.auth.currentRole() ?? 'USUARIO'));
  private readonly usuariosService = inject(UsuariosService);
  private readonly articulosService = inject(ArticulosService);
  private readonly almacenesService = inject(AlmacenesService);
  private readonly movimientosService = inject(MovimientosService);
  // Nota arquitectónica: Import cruzado dashboard -> features/inventario (se resolverá en FASE 2)
  private readonly saldosService = inject(SaldosInventarioService);
  private readonly messageService = inject(MessageService);

  // --- ESTADO DE DATOS ---
  readonly usuarios = signal<UsuarioResponse[]>([]);
  readonly articulos = signal<ArticuloResponse[]>([]);
  readonly movimientos = signal<Movimiento[]>([]);
  readonly saldos = signal<SaldoInventario[]>([]);

  // --- ESTADOS DE CARGA Y ERROR ---
  readonly isRefreshing = signal<boolean>(false);
  readonly loadingUsuarios = signal<boolean>(false);
  readonly errorUsuarios = signal<string | null>(null);

  readonly loadingArticulos = signal<boolean>(false);
  readonly errorArticulos = signal<string | null>(null);

  readonly loadingMovimientos = signal<boolean>(false);
  readonly errorMovimientos = signal<string | null>(null);

  readonly loadingSaldos = signal<boolean>(false);
  readonly errorSaldos = signal<string | null>(null);

  // --- ROLES Y PERMISOS ---
  readonly isAdmin = computed(() => this.auth.hasAnyRole(['ADMINISTRADOR']));
  // Por permiso y no por rol: así también funcionan los roles propios de cada empresa.
  readonly canViewArticulos = computed(() => this.auth.hasPermission(Permissions.ARTICULOS_CONSULTAR));
  readonly canViewInventario = computed(
    () =>
      this.auth.hasPermission(Permissions.INVENTARIO_CONSULTAR) &&
      this.auth.hasPermission(Permissions.ALMACENES_CONSULTAR)
  );

  // --- CÁLCULOS KPI ---

  // KPI 1: Usuarios activos y desactivados
  readonly usuariosActivos = computed(() => {
    return this.usuarios().filter((u) => u.activo).length;
  });

  readonly usuariosDesactivados = computed(() => {
    return this.usuarios().filter((u) => !u.activo).length;
  });

  readonly usuariosSubtext = computed(() => {
    if (!this.isAdmin()) return 'Acceso de administrador';
    const des = this.usuariosDesactivados();
    return `${des} desactivados`;
  });

  readonly usuariosSubtextClass = computed(() => {
    return this.usuariosDesactivados() > 0 ? 'text-red-500' : 'text-muted';
  });

  // KPI 2: Artículos registrados y nuevos este mes
  readonly articulosTotal = computed(() => this.articulos().length);

  readonly articulosNuevosMes = computed(() => {
    const list = this.articulos();
    const now = new Date();
    const currentMonth = now.getMonth();
    const currentYear = now.getFullYear();

    return list.filter((a) => {
      if (!a.creadoEn) return false;
      const d = new Date(a.creadoEn);
      return !isNaN(d.getTime()) && d.getMonth() === currentMonth && d.getFullYear() === currentYear;
    }).length;
  });

  readonly articulosSubtext = computed(() => {
    const nuevos = this.articulosNuevosMes();
    return `${nuevos} nuevos este mes`;
  });

  // KPI 3: Bajo punto de reorden
  readonly bajoPuntoReordenCount = computed(() => {
    const saldosMap = new Map<number, number>();
    for (const s of this.saldos()) {
      saldosMap.set(s.idArticulo, (saldosMap.get(s.idArticulo) ?? 0) + (s.cantidadDisponible || 0));
    }

    // Calcular cuántos artículos activos tienen stock <= 0 (o bajo umbral); un fantasma no tiene stock propio
    let count = 0;
    for (const art of this.articulos()) {
      if (!art.activo || art.origen === 'FANTASMA') continue;
      const stock = saldosMap.get(art.id) ?? 0;
      if (stock <= 0) {
        count++;
      }
    }
    return count;
  });

  // KPI 4: Movimientos del mes actual y % vs mes previo
  readonly movimientosMesActual = computed(() => {
    const now = new Date();
    const currentMonth = now.getMonth();
    const currentYear = now.getFullYear();

    return this.movimientos().filter((m) => {
      if (!m.fecha) return false;
      const d = new Date(m.fecha);
      return !isNaN(d.getTime()) && d.getMonth() === currentMonth && d.getFullYear() === currentYear;
    }).length;
  });

  readonly movimientosMesPrevio = computed(() => {
    const now = new Date();
    const prevDate = new Date(now.getFullYear(), now.getMonth() - 1, 1);
    const prevMonth = prevDate.getMonth();
    const prevYear = prevDate.getFullYear();

    return this.movimientos().filter((m) => {
      if (!m.fecha) return false;
      const d = new Date(m.fecha);
      return !isNaN(d.getTime()) && d.getMonth() === prevMonth && d.getFullYear() === prevYear;
    }).length;
  });

  readonly movimientosSubtext = computed(() => {
    const actual = this.movimientosMesActual();
    const previo = this.movimientosMesPrevio();
    if (previo === 0) {
      return actual > 0 ? `+100% vs. mes anterior` : `0% vs. mes anterior`;
    }
    const diff = Math.round(((actual - previo) / previo) * 100);
    const sign = diff >= 0 ? '+' : '';
    return `${sign}${diff}% vs. mes anterior`;
  });

  ngOnInit(): void {
    this.refreshData();
  }

  refreshData(): void {
    this.isRefreshing.set(true);
    this.loadUsuarios();
    this.loadArticulos();
    this.loadMovimientos();
    this.loadSaldos();
    setTimeout(() => this.isRefreshing.set(false), 600);
  }

  loadUsuarios(): void {
    if (!this.isAdmin()) return;
    this.loadingUsuarios.set(true);
    this.errorUsuarios.set(null);
    this.usuariosService.getUsuarios().subscribe({
      next: (data) => {
        this.usuarios.set(data);
        this.loadingUsuarios.set(false);
      },
      error: (err) => this.fail(err, this.loadingUsuarios, this.errorUsuarios, 'usuarios'),
    });
  }

  loadArticulos(): void {
    if (!this.canViewArticulos()) return;
    this.loadingArticulos.set(true);
    this.errorArticulos.set(null);
    this.articulosService.getArticulos().subscribe({
      next: (data) => {
        this.articulos.set(data);
        this.loadingArticulos.set(false);
      },
      error: (err) => this.fail(err, this.loadingArticulos, this.errorArticulos, 'artículos'),
    });
  }

  loadMovimientos(): void {
    if (!this.canViewInventario()) return;
    this.loadingMovimientos.set(true);
    this.errorMovimientos.set(null);

    // La API pide un almacén o un artículo: se consultan todos los almacenes activos y se unen
    // (una transferencia aparece en ambos almacenes, por eso se quitan los repetidos).
    this.almacenesService
      .getAlmacenes()
      .pipe(
        switchMap((almacenes) => {
          const activos = (almacenes ?? []).filter((a) => a.activo);
          if (activos.length === 0) {
            return of([] as Movimiento[]);
          }
          return forkJoin(
            activos.map((a) => this.movimientosService.getMovimientos({ almacenId: a.id })),
          ).pipe(
            map((listas) => [...new Map(listas.flat().map((m) => [m.id, m])).values()]),
          );
        })
      )
      .subscribe({
        next: (data) => {
          this.movimientos.set(data);
          this.loadingMovimientos.set(false);
        },
        error: (err) => this.fail(err, this.loadingMovimientos, this.errorMovimientos, 'movimientos'),
      });
  }

  loadSaldos(): void {
    if (!this.canViewInventario()) return;
    this.loadingSaldos.set(true);
    this.errorSaldos.set(null);
    this.saldosService.getSaldos().subscribe({
      next: (data) => {
        this.saldos.set(data);
        this.loadingSaldos.set(false);
      },
      error: (err) => this.fail(err, this.loadingSaldos, this.errorSaldos, 'saldos'),
    });
  }

  retryBajoReorden(): void {
    if (this.errorArticulos()) this.loadArticulos();
    if (this.errorSaldos()) this.loadSaldos();
  }

  private fail(
    err: unknown,
    loading: WritableSignal<boolean>,
    error: WritableSignal<string | null>,
    recurso: string,
  ): void {
    const e = err as { status?: number; error?: { message?: string } };
    const sinConexion = e?.status === 0;
    const message =
      e?.error?.message ||
      (sinConexion
        ? 'No se pudo conectar con el servidor.'
        : e?.status === 403
          ? 'No tienes permiso para consultar este recurso.'
          : `No se pudieron cargar los ${recurso}.`);
    error.set(message);
    loading.set(false);
    if (sinConexion) {
      this.messageService.add({ severity: 'error', summary: 'Error de red', detail: message });
    }
  }
}