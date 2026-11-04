/* ===================================================================
   Página /planes  –  planes.ts
   Tarjetas de precios oficiales: GRATIS / BASICO / INTERMEDIO / AVANZADO
   Con switch Mensual / Anual (-20%)
   =================================================================== */
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { DecimalPipe, NgClass } from '@angular/common';
import { ButtonModule } from 'primeng/button';
import { TagModule } from 'primeng/tag';
import { ProgressSpinner } from 'primeng/progressspinner';
import { SaasApiService } from '../data/saas-api.service';
import { PlanSuscripcionResponse, nombrePlan } from '../data/saas.models';
import { CompararPlanes } from '../shared/comparar-planes';
import { INCLUIDO_EN_TODOS, ResumenPlan, resumirPlanes } from '../shared/planes-resumen';
import { SeccionesPublicas } from './secciones-publicas.service';

@Component({
  selector: 'app-planes',
  standalone: true,
  imports: [DecimalPipe, NgClass, RouterLink, ButtonModule, TagModule, ProgressSpinner, CompararPlanes],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="py-16 px-4 bg-slate-50 bg-gradient-to-b from-blue-50/40 via-white to-slate-50 min-h-screen">
      <!-- Encabezado -->
      <div class="text-center mb-10 max-w-3xl mx-auto">
        <span class="inline-flex items-center gap-2 px-3.5 py-1 rounded-full text-xs font-bold bg-blue-100/80 text-blue-700 mb-4">
          <i class="pi pi-sparkles text-xs"></i>
          Planes y Suscripciones Nexo MRP
        </span>
        <h1 class="text-3xl sm:text-4xl lg:text-5xl font-black text-slate-900 tracking-tight mb-4">
          Elige el plan ideal para tu empresa
        </h1>
        <p class="text-base sm:text-lg text-slate-600 max-w-xl mx-auto">
          Empieza gratis, sin tarjeta y sin vencimiento, y elige el plan que acompañe el crecimiento de tu planta.
        </p>

        <!-- Switch Mensual / Anual -->
        <div class="mt-8 inline-flex items-center p-1.5 rounded-2xl bg-slate-100 border border-slate-200/80 shadow-xs">
          <button
            type="button"
            (click)="setPeriodo('MENSUAL')"
            class="px-5 py-2 rounded-xl text-xs sm:text-sm font-bold transition-all cursor-pointer"
            [ngClass]="periodo() === 'MENSUAL'
              ? 'bg-white text-slate-900 shadow-sm'
              : 'text-slate-600 hover:text-slate-900'"
          >
            Facturación Mensual
          </button>
          <button
            type="button"
            (click)="setPeriodo('ANUAL')"
            class="px-5 py-2 rounded-xl text-xs sm:text-sm font-bold transition-all cursor-pointer flex items-center gap-2"
            [ngClass]="periodo() === 'ANUAL'
              ? 'bg-blue-600 text-white shadow-sm'
              : 'text-slate-600 hover:text-slate-900'"
          >
            <span>Facturación Anual</span>
            <span
              class="px-2 py-0.5 rounded-full text-meta font-extrabold uppercase tracking-wider"
              [ngClass]="periodo() === 'ANUAL' ? 'bg-white/20 text-white' : 'bg-emerald-100 text-emerald-800'"
            >
              Ahorra 20%
            </span>
          </button>
        </div>
      </div>

      <!-- Carga -->
      @if (loading()) {
        <div class="flex justify-center py-20">
          <p-progress-spinner strokeWidth="4" />
        </div>
      }

      <!-- Error -->
      @if (errorMsg()) {
        <div class="max-w-md mx-auto bg-red-50 border border-red-200 rounded-xl p-6 text-center">
          <p class="text-red-600 font-medium mb-4">{{ errorMsg() }}</p>
          <p-button label="Reintentar" severity="danger" outlined (onClick)="cargarPlanes()" />
        </div>
      }

      <!-- Tarjetas de 4 planes -->
      @if (!loading() && !errorMsg()) {
        <div class="page-container grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-6 items-stretch">
          @for (plan of planes(); track plan.id) {
            <div
              [ngClass]="{
                'border-2 border-blue-600 shadow-xl shadow-blue-500/10 scale-102 z-10': esMasPopular(plan),
                'border border-slate-200/90 shadow-sm hover:border-blue-300 hover:shadow-lg': !esMasPopular(plan)
              }"
              class="relative rounded-2xl bg-white p-7 flex flex-col justify-between transition-all duration-300 hover:-translate-y-1"
            >
              <!-- Etiqueta "Más Popular" -->
              @if (esMasPopular(plan)) {
                <div class="absolute -top-3.5 left-1/2 -translate-x-1/2">
                  <span class="bg-blue-600 text-white text-meta font-black px-3.5 py-1 rounded-full shadow-md uppercase tracking-wider">
                    Más Popular
                  </span>
                </div>
              }

              <div>
                <!-- Encabezado de Plan -->
                <div class="flex items-center justify-between mb-3">
                  <h2 class="text-xl font-black text-slate-900 tracking-tight">
                    {{ nombre(plan.nombre) }}
                  </h2>
                  <div class="w-8 h-8 rounded-lg flex items-center justify-center text-sm"
                    [ngClass]="esMasPopular(plan) ? 'bg-blue-100 text-blue-600' : 'bg-slate-100 text-slate-600'">
                    <i [class]="getPlanIcon(plan.nombre)"></i>
                  </div>
                </div>

                <!-- Descripción -->
                <p class="text-xs text-slate-500 leading-relaxed min-h-[36px] mb-6">
                  {{ plan.descripcion || 'Plan de gestión empresarial para manufactura.' }}
                </p>

                <!-- Bloque de Precio -->
                <div class="mb-6 pt-4 border-t border-slate-100">
                  @if (esGratis(plan)) {
                    <div class="flex items-baseline gap-1">
                      <span class="text-4xl font-black text-slate-900">&#36;0</span>
                      <span class="text-xs font-bold text-slate-400">/ siempre</span>
                    </div>
                    <p class="text-meta text-emerald-600 font-semibold mt-1">Sin tarjeta de crédito</p>
                  } @else {
                    @if (periodo() === 'MENSUAL') {
                      <div class="flex items-baseline gap-1">
                        <span class="text-4xl font-black text-slate-900">
                          &#36;{{ plan.precioMensual | number:'1.0-0' }}
                        </span>
                        <span class="text-xs font-medium text-slate-500">/mes</span>
                      </div>
                      <p class="text-meta text-slate-400 mt-1">Facturado mensualmente</p>
                    } @else {
                      <div class="flex items-baseline gap-1.5 flex-wrap">
                        <span class="text-4xl font-black text-blue-600">
                          &#36;{{ (plan.precioAnual ? (plan.precioAnual / 12) : (plan.precioMensual * 0.8)) | number:'1.2-2' }}
                        </span>
                        <span class="text-xs font-medium text-slate-500">/mes</span>
                        <span class="text-xs text-slate-400 line-through">
                          &#36;{{ plan.precioMensual | number:'1.0-0' }}
                        </span>
                      </div>
                      <p class="text-meta text-emerald-600 font-semibold mt-1">
                        &#36;{{ plan.precioAnual || (plan.precioMensual * 12 * 0.8) | number:'1.2-2' }} al año (-20%)
                      </p>
                    }
                  }
                </div>

                <!-- Capacidad y lo que agrega frente al plan anterior -->
                @if (resumen(plan); as r) {
                  <ul class="mb-4 space-y-1.5 border-b border-slate-100 pb-4 text-xs text-slate-700">
                    @for (limite of r.limites; track limite.icono) {
                      <li class="flex items-center gap-2">
                        <i class="pi {{ limite.icono }} w-4 text-center text-slate-500" aria-hidden="true"></i>{{ limite.texto }}
                      </li>
                    }
                  </ul>
                  <div class="space-y-2 mb-8 text-xs">
                    <p class="font-bold text-slate-700 uppercase tracking-wider text-meta mb-2">
                      {{ r.anterior ? 'Todo lo de ' + r.anterior + ', más:' : 'Incluye:' }}
                    </p>
                    @for (novedad of r.novedades; track novedad) {
                      <div class="flex items-start gap-2.5 text-slate-600">
                        <i class="pi pi-check text-blue-600 font-bold text-meta mt-0.5 shrink-0" aria-hidden="true"></i>
                        <span class="leading-snug">{{ novedad }}</span>
                      </div>
                    }
                  </div>
                }
              </div>

              <!-- Botón de Acción -->
              <button
                type="button"
                (click)="elegirPlan(plan)"
                class="w-full py-3 px-4 rounded-xl font-bold text-xs sm:text-sm transition-all cursor-pointer text-center"
                [ngClass]="{
                  'bg-blue-600 hover:bg-blue-700 text-white shadow-md shadow-blue-500/25 hover:-translate-y-0.5': esMasPopular(plan),
                  'bg-slate-900 hover:bg-slate-800 text-white': esGratis(plan),
                  'border border-blue-600 text-blue-600 hover:bg-blue-50': !esMasPopular(plan) && !esGratis(plan)
                }"
              >
                {{ esGratis(plan) ? 'Comenzar gratis' : 'Elegir ' + nombre(plan.nombre) }}
              </button>

            </div>
          }
        </div>
      }

      @if (!loading() && !errorMsg()) {
        <div class="page-container mt-8 space-y-4">
          <div class="flex flex-col items-center gap-2 rounded-2xl border border-slate-200 bg-white px-5 py-4 text-center text-xs text-slate-600 sm:flex-row sm:justify-between sm:text-left">
            <p><span class="font-semibold text-slate-900">Todos los planes incluyen:</span> {{ incluidoEnTodos }}.</p>
            <button type="button" (click)="verComparacion.set(!verComparacion())" [attr.aria-expanded]="verComparacion()"
              class="inline-flex shrink-0 items-center gap-1.5 font-bold text-blue-600 hover:underline">
              {{ verComparacion() ? 'Ocultar la comparación' : 'Comparar planes en detalle' }}
              <i class="pi text-meta" [class.pi-chevron-down]="!verComparacion()" [class.pi-chevron-up]="verComparacion()" aria-hidden="true"></i>
            </button>
          </div>
          @if (verComparacion()) {
            <div class="rounded-2xl bg-white p-2 tema-fijo-claro">
              <app-comparar-planes [planes]="planes()" [periodicidad]="periodo()" />
            </div>
          }
        </div>
      }

      <!-- Enlace al login -->
      <p class="text-center text-slate-500 text-sm mt-12">
        ¿Ya tienes cuenta en Nexo MRP?
        <a routerLink="/login" class="text-blue-600 font-bold hover:underline ml-1">Inicia sesión</a>
      </p>
    </section>
  `,
})
export class PlanesPage implements OnInit {
  private readonly api = inject(SaasApiService);
  private readonly router = inject(Router);

  readonly planes = signal<PlanSuscripcionResponse[]>([]);
  protected readonly nombre = nombrePlan;
  protected readonly esGratis = (plan: PlanSuscripcionResponse): boolean => !plan.precioMensual;
  readonly loading = signal(true);
  readonly errorMsg = signal<string | null>(null);
  readonly periodo = signal<'MENSUAL' | 'ANUAL'>('MENSUAL');
  readonly verComparacion = signal(false);
  private readonly resumenes = computed(() => resumirPlanes(this.planes()));
  protected readonly incluidoEnTodos = INCLUIDO_EN_TODOS.join(', ').toLowerCase().replace(/^./, (c) => c.toUpperCase());

  constructor() {
    const secciones = inject(SeccionesPublicas);
    secciones.activa.set('planes');
    inject(DestroyRef).onDestroy(() => secciones.activa.set(null));
  }

  ngOnInit(): void {
    this.cargarPlanes();
  }

  setPeriodo(p: 'MENSUAL' | 'ANUAL'): void {
    this.periodo.set(p);
  }

  cargarPlanes(): void {
    this.loading.set(true);
    this.errorMsg.set(null);
    this.api.getPlanes().subscribe({
      next: (data) => {
        this.planes.set(data);
        this.loading.set(false);
      },
      error: () => {
        this.errorMsg.set('No se pudieron cargar los planes. Intenta de nuevo.');
        this.loading.set(false);
      },
    });
  }

  protected resumen(plan: PlanSuscripcionResponse): ResumenPlan | undefined {
    return this.resumenes().find((r) => r.plan.id === plan.id);
  }

  esMasPopular(plan: PlanSuscripcionResponse): boolean {
    return plan.nombre.toUpperCase() === 'INTERMEDIO';
  }

  getPlanIcon(nombre: string): string {
    const n = nombre.toUpperCase();
    if (n.includes('GRATIS')) return 'pi pi-gift';
    if (n.includes('BASICO')) return 'pi pi-box';
    if (n.includes('INTERMEDIO')) return 'pi pi-building';
    return 'pi pi-crown';
  }

  elegirPlan(plan: PlanSuscripcionResponse): void {
    void this.router.navigate(['/registro-empresa'], {
      queryParams: {
        planId: plan.id,
        plan: plan.id,
        periodo: this.periodo(),
      },
    });
  }
}
