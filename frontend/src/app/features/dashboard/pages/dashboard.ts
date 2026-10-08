import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { AuthService } from '../../../core/auth/auth.service';
import { UsuariosService } from '../../usuarios/services/usuarios.service';
import { ArticulosService } from '../../../core/services/articulos.service';
import { MovimientosService } from '../../movimientos/services/movimientos.service';
import { SaldosService } from '../../inventario/services/saldos.service';
import { UsuarioResponse } from '../../usuarios/models/usuario.model';
import { ArticuloResponse } from '../../../shared/models/articulo.models';
import { Movimiento } from '../../movimientos/models/movimiento.model';
import { StockResponse } from '../../inventario/models/stock.model';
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
  styleUrl: './dashboard.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Dashboard implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly usuariosService = inject(UsuariosService);
  private readonly articulosService = inject(ArticulosService);
  private readonly movimientosService = inject(MovimientosService);
  private readonly saldosService = inject(SaldosService);

  // --- ESTADO DE DATOS ---
  readonly usuarios = signal<UsuarioResponse[]>([]);
  readonly articulos = signal<ArticuloResponse[]>([]);
  readonly movimientos = signal<Movimiento[]>([]);
  readonly saldos = signal<StockResponse[]>([]);

  // --- ESTADOS DE CARGA Y ERROR ---
  readonly isRefreshing = signal<boolean>(false);
  readonly loadingUsuarios = signal<boolean>(false);
  readonly errorUsuarios = signal<boolean>(false);

  readonly loadingArticulos = signal<boolean>(false);
  readonly errorArticulos = signal<boolean>(false);

  readonly loadingMovimientos = signal<boolean>(false);
  readonly errorMovimientos = signal<boolean>(false);

  readonly loadingSaldos = signal<boolean>(false);
  readonly errorSaldos = signal<boolean>(false);

  // --- ROLES Y PERMISOS ---
  readonly isAdmin = computed(() => this.auth.hasAnyRole(['ADMINISTRADOR']));
  readonly canViewArticulos = computed(() =>
    this.auth.hasAnyRole(['ADMINISTRADOR', 'PLANIFICADOR', 'JEFE_PRODUCCION', 'COMPRADOR'])
  );
  readonly canViewInventario = computed(() =>
    this.auth.hasAnyRole(['ADMINISTRADOR', 'ALMACENERO', 'PLANIFICADOR', 'COMPRADOR', 'JEFE_PRODUCCION'])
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
    return this.usuariosDesactivados() > 0 ? 'text-red-500' : 'text-slate-400';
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

    // Calcular cuántos artículos activos tienen stock <= 0 (o bajo umbral)
    let count = 0;
    for (const art of this.articulos()) {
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

    // 1. Usuarios (solo para ADMINISTRADOR)
    if (this.isAdmin()) {
      this.loadingUsuarios.set(true);
      this.errorUsuarios.set(false);
      this.usuariosService.getUsuarios().subscribe({
        next: (data) => {
          this.usuarios.set(data);
          this.loadingUsuarios.set(false);
        },
        error: () => {
          this.errorUsuarios.set(true);
          this.loadingUsuarios.set(false);
        },
      });
    }

    // 2. Artículos
    if (this.canViewArticulos()) {
      this.loadingArticulos.set(true);
      this.errorArticulos.set(false);
      this.articulosService.getArticulos().subscribe({
        next: (data) => {
          this.articulos.set(data);
          this.loadingArticulos.set(false);
        },
        error: () => {
          this.errorArticulos.set(true);
          this.loadingArticulos.set(false);
        },
      });
    }

    // 3. Movimientos
    if (this.canViewInventario()) {
      this.loadingMovimientos.set(true);
      this.errorMovimientos.set(false);
      this.movimientosService.getMovimientos().subscribe({
        next: (data) => {
          this.movimientos.set(data);
          this.loadingMovimientos.set(false);
        },
        error: () => {
          this.errorMovimientos.set(true);
          this.loadingMovimientos.set(false);
        },
      });

      // 4. Saldos de inventario
      this.loadingSaldos.set(true);
      this.errorSaldos.set(false);
      this.saldosService.getSaldos().subscribe({
        next: (data) => {
          this.saldos.set(data);
          this.loadingSaldos.set(false);
        },
        error: () => {
          this.errorSaldos.set(true);
          this.loadingSaldos.set(false);
        },
      });
    }

    setTimeout(() => {
      this.isRefreshing.set(false);
    }, 600);
  }
}
