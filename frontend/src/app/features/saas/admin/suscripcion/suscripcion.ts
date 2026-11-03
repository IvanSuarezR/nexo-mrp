import {
  ChangeDetectionStrategy,
  Component,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { DatePipe, DecimalPipe, CommonModule } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';

import { ButtonModule } from 'primeng/button';
import { ProgressSpinner } from 'primeng/progressspinner';

import { AuthService } from '@core/auth/auth.service';
import { SaasApiService } from '../../data/saas-api.service';
import { SaasStore } from '../../data/saas.store';
import {
  ConsumoRecursoDto,
  CuestionarioOnboardingResponse,
  MiSuscripcionResponse,
  PeriodicidadSaas,
  estadoSuscripcion,
  nombrePlan,
} from '../../data/saas.models';
import { UpgradePlanDialog } from './upgrade-plan-dialog';

@Component({
  selector: 'app-suscripcion',
  standalone: true,
  imports: [
    CommonModule,
    DecimalPipe,
    DatePipe,
    ButtonModule,
    ProgressSpinner,
    UpgradePlanDialog,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './suscripcion.html',
})
export class SuscripcionPage implements OnInit {
  private readonly api = inject(SaasApiService);
  private readonly store = inject(SaasStore);
  private readonly auth = inject(AuthService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  protected readonly estadoEnPalabras = estadoSuscripcion;
  protected readonly nombreDelPlan = nombrePlan;

  readonly loading = signal(false);
  readonly errorMsg = signal<string | null>(null);
  readonly upgradeVisible = signal(false);
  readonly planPreseleccionado = signal<number | null>(null);
  readonly periodoPreseleccionado = signal<PeriodicidadSaas | null>(null);
  readonly datos = this.store.suscripcion;
  readonly onboarding = signal<CuestionarioOnboardingResponse | null>(null);

  ngOnInit(): void {
    // Llega con ?plan=&periodo= desde el registro: abre el pago del plan elegido una sola vez.
    const parametros = this.route.snapshot.queryParamMap;
    const plan = Number(parametros.get('plan'));
    if (plan) {
      this.planPreseleccionado.set(plan);
      this.periodoPreseleccionado.set(parametros.get('periodo') === 'ANUAL' ? 'ANUAL' : 'MENSUAL');
      this.upgradeVisible.set(true);
      void this.router.navigate([], { relativeTo: this.route, queryParams: {}, replaceUrl: true });
    }
    if (!this.store.suscripcion()) {
      this.cargar();
    } else {
      this.cargarOnboarding();
    }
  }

  cargar(): void {
    this.loading.set(true);
    this.errorMsg.set(null);
    this.api.getMiSuscripcion().subscribe({
      next: (data) => {
        this.store.setSuscripcion(data);
        this.loading.set(false);
      },
      error: () => {
        this.errorMsg.set('No se pudo cargar la información de la suscripción.');
        this.loading.set(false);
      },
    });
    this.cargarOnboarding();
  }

  cargarOnboarding(): void {
    this.api.getMiOnboarding().subscribe({
      next: (onb) => this.onboarding.set(onb),
      error: () => {},
    });
  }

  actualizarStore(suscripcion: MiSuscripcionResponse): void {
    this.store.setSuscripcion(suscripcion);
    this.errorMsg.set(null);
    // El token guarda los módulos del plan: se renueva para que el menú muestre los nuevos.
    this.auth.syncPlanModules().subscribe();
  }

  porcentaje(recurso: ConsumoRecursoDto): number {
    if (!recurso.limite || recurso.limite === 0) return 0;
    return Math.min(100, Math.round((recurso.usados / recurso.limite) * 100));
  }

  moduloInfo(modulo: string): { label: string; icon: string } {
    const map: Record<string, { label: string; icon: string }> = {
      CATALOGO: { label: 'Catálogo de Artículos', icon: 'pi pi-box' },
      INVENTARIOS: { label: 'Inventarios y Almacenes', icon: 'pi pi-database' },
      PRODUCCION_BASICA: { label: 'Producción & Estructuras BOM', icon: 'pi pi-sitemap' },
      DEMANDA_PEDIDOS: { label: 'Demanda & Pedidos de Clientes', icon: 'pi pi-shopping-bag' },
      MPS: { label: 'Plan Maestro de Producción (MPS)', icon: 'pi pi-calendar' },
      MOTOR_MRP: { label: 'Motor de Planificación MRP', icon: 'pi pi-cog' },
      PROVEEDORES: { label: 'Gestión de Proveedores', icon: 'pi pi-truck' },
      REPORTES: { label: 'Reportes y Analítica', icon: 'pi pi-chart-bar' },
      NOTIFICACIONES: { label: 'Alertas & Notificaciones', icon: 'pi pi-bell' },
      REPORTES_IA: { label: 'Consultas de Voz & IA', icon: 'pi pi-sparkles' },
      RESPALDOS: { label: 'Respaldos y Restauración', icon: 'pi pi-server' },
    };
    return map[modulo] || { label: modulo, icon: 'pi pi-check-circle' };
  }

  tipoManufacturaLabel(tipo?: string): string {
    const map: Record<string, string> = {
      POR_LOTES: 'Por lotes continuos',
      A_PEDIDO: 'A pedido (MTO)',
      MTO: 'A pedido (MTO)',
      PARA_STOCK: 'Para stock continuo (MTS)',
      MTS: 'Para stock (MTS)',
      ATO: 'Ensamble a pedido (ATO)',
      DISCRETA: 'Manufactura discreta',
      PROCESOS: 'Manufactura por procesos',
    };
    return (tipo && map[tipo]) || tipo || 'No especificado';
  }

  rubroLabel(rubro?: string): string {
    const map: Record<string, string> = {
      MANUFACTURA_GENERAL: 'Manufactura general',
      ALIMENTOS_BEBIDAS: 'Alimentos y bebidas',
      MADERA_MUEBLES: 'Madera y muebles',
      MADERA: 'Madera y muebles',
      TEXTIL_CONFECCION: 'Textil y confección',
      METALMECANICA: 'Metalmecánica',
      QUIMICA_COSMETICA: 'Química y cosmética',
      ELECTRONICA_ENSAMBLAGE: 'Electrónica y ensamblaje',
    };
    return (rubro && map[rubro]) || rubro || 'No especificado';
  }
}

