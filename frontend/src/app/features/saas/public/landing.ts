import {
  AfterViewInit,
  ChangeDetectionStrategy,
  Component,
  OnDestroy,
  OnInit,
  inject,
  signal,
} from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { SaasApiService } from '../data/saas-api.service';
import { PlanSuscripcionResponse } from '../data/saas.models';
import { PublicFooter } from './public-footer';
import { HeroMockupComponent } from './components/hero-mockup.component';
import { SeccionesPublicas, SeccionPublica } from './secciones-publicas.service';
import {
  FEATURES_DATA,
  BENEFITS_DATA,
} from './landing.data';

@Component({
  selector: 'app-landing',
  standalone: true,
  imports: [DecimalPipe, FormsModule, RouterLink, PublicFooter, HeroMockupComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="w-full bg-white text-slate-900 font-sans selection:bg-emerald-400 selection:text-slate-950">
      
      <!-- HERO COMPLETO CON CAPTURA DE EMAIL NEXOMRP -->
      <section class="relative min-h-[calc(100vh-5rem)] flex items-center py-8 lg:py-0 overflow-hidden bg-[#07111e] text-white">
        <div
          class="absolute inset-0 bg-cover bg-right lg:bg-center opacity-40 pointer-events-none"
          style="background-image: url('https://images.unsplash.com/photo-1586528116311-ad8dd3c8310d?auto=format&fit=crop&w=2200&q=90');"
        ></div>
        <div class="absolute inset-0 bg-gradient-to-r from-[#07111e] via-[#07111e]/90 to-transparent pointer-events-none"></div>
        <div class="absolute inset-0 bg-gradient-to-b from-transparent via-[#07111e]/30 to-[#07111e] pointer-events-none"></div>

        <div class="relative w-full max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 z-10">
          <div class="grid grid-cols-1 lg:grid-cols-12 gap-8 items-center">
            
            <div class="lg:col-span-5 space-y-6 text-center lg:text-left">
              <div class="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full bg-emerald-500/15 border border-emerald-400/30 text-emerald-300 text-xs font-semibold backdrop-blur-md">
                <span class="w-2 h-2 rounded-full bg-[#27e3ab] animate-pulse"></span>
                <span>Sistema MRP en la nube • Multitenant</span>
              </div>

              <h1 class="text-4xl sm:text-5xl lg:text-[44px] xl:text-5xl font-black text-white tracking-tight leading-[1.12]">
                Planifica, controla y haz crecer tu <span class="text-[#27e3ab]">producción.</span>
              </h1>

              <p class="text-sm sm:text-base text-slate-300 max-w-xl mx-auto lg:mx-0 leading-relaxed font-normal">
                NexoMRP es el sistema de gestión y planificación de recursos diseñado para manufactura y talleres. Controla inventario, órdenes y listas de materiales en una plataforma ágil.
              </p>

              <!-- BARRA DE REGISTRO DIRECTO ESTILO NEXOMRP -->
              <div class="pt-1">
                <form (ngSubmit)="comenzarConEmail()" class="flex flex-col sm:flex-row items-center gap-2 max-w-md mx-auto lg:mx-0">
                  <div class="relative w-full">
                    <i class="pi pi-envelope absolute left-4 top-1/2 -translate-y-1/2 text-slate-400 text-xs"></i>
                    <input
                      type="email"
                      [(ngModel)]="correoLead"
                      name="correoLead"
                      placeholder="Ingresa tu correo de trabajo..."
                      class="w-full pl-10 pr-4 py-3.5 rounded-full bg-slate-900/90 border border-slate-700 text-white text-xs placeholder:text-slate-400 focus:outline-none focus:border-[#27e3ab] focus:ring-2 focus:ring-[#27e3ab]/20 transition-all shadow-inner"
                    />
                  </div>
                  <button
                    type="submit"
                    class="w-full sm:w-auto shrink-0 px-6 py-3.5 rounded-full bg-[#27e3ab] hover:bg-[#20cf9b] text-slate-950 font-black text-xs shadow-xl shadow-emerald-500/30 transition-all cursor-pointer flex items-center justify-center gap-1.5"
                  >
                    <span>Comenzar gratis</span>
                    <i class="pi pi-arrow-right text-[10px]"></i>
                  </button>
                </form>

                <!-- MICRO BADGES DE CONFIANZA NEXOMRP -->
                <div class="flex items-center justify-center lg:justify-start gap-4 pt-3 text-[11px] text-slate-400">
                  <span class="flex items-center gap-1">
                    <i class="pi pi-check text-[#27e3ab] text-[10px]"></i> 14 días gratis
                  </span>
                  <span class="flex items-center gap-1">
                    <i class="pi pi-check text-[#27e3ab] text-[10px]"></i> Sin tarjeta de crédito
                  </span>
                  <span class="flex items-center gap-1">
                    <i class="pi pi-check text-[#27e3ab] text-[10px]"></i> Configuración en 1 min
                  </span>
                </div>
              </div>

              <!-- Tres bullets de pie del Hero -->
              <div class="grid grid-cols-3 gap-3 pt-6 border-t border-slate-800/90 text-left text-xs text-slate-400">
                <div class="flex items-center gap-2.5">
                  <div class="w-8 h-8 rounded-lg bg-emerald-500/10 border border-emerald-500/20 text-[#27e3ab] flex items-center justify-center shrink-0">
                    <i class="pi pi-building text-sm"></i>
                  </div>
                  <div>
                    <span class="font-bold text-white block text-xs">Multitenant</span>
                    <span class="text-[10px] text-slate-400">Varias empresas</span>
                  </div>
                </div>

                <div class="flex items-center gap-2.5">
                  <div class="w-8 h-8 rounded-lg bg-emerald-500/10 border border-emerald-500/20 text-[#27e3ab] flex items-center justify-center shrink-0">
                    <i class="pi pi-shield text-sm"></i>
                  </div>
                  <div>
                    <span class="font-bold text-white block text-xs">Seguro</span>
                    <span class="text-[10px] text-slate-400">Roles y auditoría</span>
                  </div>
                </div>

                <div class="flex items-center gap-2.5">
                  <div class="w-8 h-8 rounded-lg bg-emerald-500/10 border border-emerald-500/20 text-[#27e3ab] flex items-center justify-center shrink-0">
                    <i class="pi pi-cloud text-sm"></i>
                  </div>
                  <div>
                    <span class="font-bold text-white block text-xs">En la nube</span>
                    <span class="text-[10px] text-slate-400">Acceso 24/7</span>
                  </div>
                </div>
              </div>

            </div>

            <div class="lg:col-span-7">
              <app-hero-mockup />
            </div>

          </div>
        </div>
      </section>

      <!-- CARACTERÍSTICAS -->
      <section class="py-24 bg-white text-slate-900 scroll-mt-20" id="caracteristicas">
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div class="max-w-3xl mb-14">
            <span class="text-xs font-bold text-emerald-600 uppercase tracking-widest block mb-1">Módulos integrados</span>
            <h2 class="text-3xl sm:text-4xl font-black text-slate-900 tracking-tight">Todo lo que necesitas en un solo lugar</h2>
            <p class="text-slate-500 text-sm mt-2">Módulos sencillos y potentes para coordinar tus compras, stock e inventario con la demanda real de fabricación.</p>
          </div>

          <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            @for (f of features; track f.title) {
              <div class="rounded-2xl border border-slate-200/90 p-6 hover:shadow-xl hover:border-emerald-300 transition-all flex flex-col justify-between bg-white group">
                <div>
                  <div class="w-12 h-12 rounded-xl bg-emerald-50 text-emerald-600 flex items-center justify-center mb-5 group-hover:bg-[#27e3ab] group-hover:text-slate-950 transition-all">
                    <i [class]="'pi ' + f.icon + ' text-xl'"></i>
                  </div>
                  <h3 class="text-base font-bold text-slate-900 mb-2">{{ f.title }}</h3>
                  <p class="text-xs text-slate-500 leading-relaxed">{{ f.description }}</p>
                </div>
              </div>
            }
          </div>
        </div>
      </section>

      <!-- MULTITENANT (FONDO CLARO) -->
      <section class="py-24 bg-slate-50 border-t border-slate-200 text-slate-900" id="multitenant">
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div class="grid grid-cols-1 lg:grid-cols-12 gap-12 items-center">
            
            <div class="lg:col-span-6 rounded-2xl border border-slate-200 bg-white p-5 shadow-xl text-xs space-y-3">
              <div class="flex items-center justify-between pb-2 border-b border-slate-100">
                <span class="font-bold text-slate-800">Planificación de producción</span>
                <span class="text-[10px] text-emerald-700 font-bold bg-emerald-50 border border-emerald-100 px-2 py-0.5 rounded">Gantt en vivo</span>
              </div>
              <div class="space-y-2.5 py-2">
                <div class="flex items-center gap-2">
                  <span class="w-20 text-[9px] text-slate-400 font-medium">Mesa Oficina</span>
                  <div class="flex-1 bg-slate-100 h-3 rounded overflow-hidden">
                    <div class="w-2/3 bg-emerald-500 h-full"></div>
                  </div>
                </div>
                <div class="flex items-center gap-2">
                  <span class="w-20 text-[9px] text-slate-400 font-medium">Silla Ergon.</span>
                  <div class="flex-1 bg-slate-100 h-3 rounded overflow-hidden">
                    <div class="w-1/2 bg-sky-400 h-full"></div>
                  </div>
                </div>
                <div class="flex items-center gap-2">
                  <span class="w-20 text-[9px] text-slate-400 font-medium">Estantería</span>
                  <div class="flex-1 bg-slate-100 h-3 rounded overflow-hidden">
                    <div class="w-4/5 bg-amber-400 h-full"></div>
                  </div>
                </div>
              </div>
              <div class="grid grid-cols-3 gap-2.5 pt-3 border-t border-slate-100">
                <div class="p-2.5 rounded-xl bg-slate-50 border border-slate-200 text-center">
                  <i class="pi pi-building text-slate-500 text-lg"></i>
                  <span class="block font-bold text-[10px] mt-1 text-slate-700">Empresa A</span>
                </div>
                <div class="p-2.5 rounded-xl bg-emerald-50 border border-emerald-200 text-center shadow-xs">
                  <i class="pi pi-building text-emerald-600 text-lg"></i>
                  <span class="block font-bold text-[10px] mt-1 text-emerald-950">Empresa B</span>
                </div>
                <div class="p-2.5 rounded-xl bg-slate-50 border border-slate-200 text-center">
                  <i class="pi pi-building text-slate-500 text-lg"></i>
                  <span class="block font-bold text-[10px] mt-1 text-slate-700">Empresa C</span>
                </div>
              </div>
            </div>

            <div class="lg:col-span-6 space-y-4">
              <span class="text-xs font-bold text-emerald-700 bg-emerald-50 border border-emerald-200 px-3 py-1 rounded-full uppercase tracking-wider">
                Multitenant
              </span>
              <h2 class="text-3xl sm:text-4xl font-black text-slate-900 tracking-tight">
                Cada empresa, su propio espacio de trabajo
              </h2>
              <p class="text-slate-600 text-sm leading-relaxed">
                NexoMRP te permite gestionar múltiples empresas en un solo sistema, con separación total de datos, usuarios y configuraciones.
              </p>

              <ul class="space-y-3 pt-2 text-xs sm:text-sm text-slate-700">
                <li class="flex items-center gap-2.5">
                  <i class="pi pi-check-circle text-emerald-500 font-bold"></i>
                  <span>Datos aislados por empresa</span>
                </li>
                <li class="flex items-center gap-2.5">
                  <i class="pi pi-check-circle text-emerald-500 font-bold"></i>
                  <span>Configuración independiente</span>
                </li>
                <li class="flex items-center gap-2.5">
                  <i class="pi pi-check-circle text-emerald-500 font-bold"></i>
                  <span>Gestión de usuarios y roles por tenant</span>
                </li>
                <li class="flex items-center gap-2.5">
                  <i class="pi pi-check-circle text-emerald-500 font-bold"></i>
                  <span>Ideal para grupos empresariales</span>
                </li>
              </ul>
            </div>

          </div>
        </div>
      </section>

      <!-- BENEFICIOS (FONDO BLANCO) -->
      <section class="py-24 bg-white text-slate-900 border-t border-slate-200 scroll-mt-20" id="clientes">
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div class="grid grid-cols-1 lg:grid-cols-12 gap-12 items-center">
            <div class="lg:col-span-6 space-y-6">
              <div class="border-l-4 border-emerald-500 pl-4">
                <h2 class="text-3xl font-black text-slate-900 tracking-tight">Beneficios que se notan desde el primer día</h2>
                <p class="text-xs sm:text-sm text-slate-500 mt-1">NexoMRP no solo organiza tu operación, sino que te da la información que necesitas para tomar decisiones estratégicas.</p>
              </div>

              <div class="grid grid-cols-1 sm:grid-cols-2 gap-5 pt-2">
                @for (b of benefits; track b.title) {
                  <div class="space-y-1">
                    <div class="flex items-center gap-2">
                      <i [class]="'pi ' + b.icon + ' text-emerald-600 font-bold text-sm'"></i>
                      <h4 class="font-bold text-xs text-slate-900">{{ b.title }}</h4>
                    </div>
                    <p class="text-[11px] text-slate-500 pl-5">{{ b.description }}</p>
                  </div>
                }
              </div>
            </div>

            <div class="lg:col-span-6 relative">
              <div class="rounded-3xl overflow-hidden shadow-2xl border border-slate-200">
                <img
                  src="https://images.unsplash.com/photo-1531403009284-440f080d1e12?auto=format&fit=crop&w=800&q=80"
                  alt="NexoMRP en acción"
                  class="w-full h-80 object-cover"
                />
              </div>
              <span class="absolute -bottom-4 right-6 bg-[#07111e] text-[#27e3ab] border border-emerald-500/30 text-[11px] font-bold px-4 py-1.5 rounded-full shadow-lg">
                Tu empresa, siempre conectada
              </span>
            </div>
          </div>
        </div>
      </section>

      <!-- SECCIÓN DE PLANES CON TARJETAS BLANCAS -->
      <section class="py-24 bg-slate-50/80 border-t border-slate-200 text-slate-900 scroll-mt-20" id="planes">
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          
          <div class="flex flex-col md:flex-row md:items-end justify-between mb-14 gap-6">
            <div>
              <span class="text-xs font-bold text-emerald-600 uppercase tracking-widest block mb-1">Precios transparentes</span>
              <h2 class="text-3xl font-black text-slate-900 tracking-tight">Planes que escalan con tu manufactura</h2>
              <p class="text-xs text-slate-500 mt-1">Sin compromisos forzados. Elige el plan que mejor se adapte a tu planta.</p>
            </div>

            <!-- Toggle Mensual / Anual -->
            <div class="inline-flex items-center bg-slate-200/80 p-1.5 rounded-full border border-slate-300 self-start md:self-auto">
              <button
                type="button"
                (click)="periodo.set('MENSUAL')"
                [class.bg-white]="periodo() === 'MENSUAL'"
                [class.text-slate-900]="periodo() === 'MENSUAL'"
                [class.shadow-sm]="periodo() === 'MENSUAL'"
                [class.text-slate-600]="periodo() !== 'MENSUAL'"
                class="px-5 py-2 rounded-full text-xs font-bold transition-all cursor-pointer"
              >
                Mensual
              </button>
              <button
                type="button"
                (click)="periodo.set('ANUAL')"
                [class.bg-white]="periodo() === 'ANUAL'"
                [class.text-slate-900]="periodo() === 'ANUAL'"
                [class.shadow-sm]="periodo() === 'ANUAL'"
                [class.text-slate-600]="periodo() !== 'ANUAL'"
                class="px-5 py-2 rounded-full text-xs font-bold transition-all flex items-center gap-1.5 cursor-pointer"
              >
                <span>Anual</span>
                <span class="bg-emerald-100 text-emerald-800 text-[9px] px-1.5 py-0.5 rounded-full font-black border border-emerald-200">-20%</span>
              </button>
            </div>
          </div>

          <!-- 4 TARJETAS CON FONDO BLANCO PURO -->
          <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6 items-stretch max-w-7xl mx-auto">
            @for (p of planes(); track p.id) {
              <div
                class="relative rounded-2xl bg-white p-7 flex flex-col justify-between transition-all duration-300"
                [class.border-2]="esPopular(p.nombre)"
                [class.border-emerald-500]="esPopular(p.nombre)"
                [class.shadow-xl]="esPopular(p.nombre)"
                [class.border]="!esPopular(p.nombre)"
                [class.border-slate-200]="!esPopular(p.nombre)"
                [class.shadow-sm]="!esPopular(p.nombre)"
              >
                @if (esPopular(p.nombre)) {
                  <span class="absolute -top-3.5 left-1/2 -translate-x-1/2 bg-emerald-500 text-slate-950 text-[10px] font-black px-4 py-1 rounded-full uppercase tracking-wider shadow-md">
                    MÁS POPULAR
                  </span>
                }

                <div>
                  <div class="flex items-start justify-between">
                    <div>
                      <h3 class="text-base font-black text-slate-900 tracking-wide uppercase">{{ p.nombre }}</h3>
                      <p class="text-[11px] text-slate-500 mt-2 min-h-[34px] leading-relaxed">
                        {{ p.descripcion || obtenerDescripcion(p.nombre) }}
                      </p>
                    </div>
                    <div class="w-8 h-8 rounded-lg bg-emerald-50 text-emerald-600 flex items-center justify-center shrink-0 ml-2">
                      <i [class]="'pi ' + obtenerIcono(p.nombre) + ' text-xs'"></i>
                    </div>
                  </div>

                  <div class="mt-6 mb-4">
                    <div class="flex items-baseline gap-1">
                      <span class="text-3xl font-black text-slate-900">\${{ obtenerPrecio(p) | number:'1.0-0' }}</span>
                      <span class="text-xs text-slate-400 font-medium">/ {{ esGratis(p) ? 'siempre' : 'mes' }}</span>
                    </div>
                    @if (esGratis(p)) {
                      <p class="text-xs text-emerald-600 font-bold mt-1">Sin tarjeta de crédito</p>
                    } @else {
                      <p class="text-xs text-slate-400 mt-1">Facturado mensualmente</p>
                    }
                  </div>

                  <div class="border-t border-slate-100 pt-5 mb-8">
                    <span class="text-[10px] font-black text-slate-800 tracking-wider uppercase block mb-3">INCLUYE:</span>
                    <ul class="space-y-2.5 text-xs text-slate-600">
                      <li class="flex items-start gap-2">
                        <span class="text-emerald-500 font-black text-xs leading-none">✓</span>
                        <span>{{ p.maxUsuarios ? p.maxUsuarios + ' usuarios' : 'Usuarios ilimitados' }}</span>
                      </li>
                      <li class="flex items-start gap-2">
                        <span class="text-emerald-500 font-black text-xs leading-none">✓</span>
                        <span>{{ p.maxAlmacenes ? p.maxAlmacenes + ' almacenes' : 'Almacenes ilimitados' }}</span>
                      </li>
                      <li class="flex items-start gap-2">
                        <span class="text-emerald-500 font-black text-xs leading-none">✓</span>
                        <span>{{ p.maxArticulos ? 'Hasta ' + p.maxArticulos + ' productos' : 'Productos ilimitados' }}</span>
                      </li>
                      <li class="flex items-start gap-2">
                        <span class="text-emerald-500 font-black text-xs leading-none">✓</span>
                        <span>Inventario y órdenes de producción</span>
                      </li>
                      @if (p.reportesVozIa) {
                        <li class="flex items-start gap-2">
                          <span class="text-emerald-500 font-black text-xs leading-none">✓</span>
                          <span>Reportes avanzados con IA</span>
                        </li>
                      }
                      @if (p.backupsAutomaticos) {
                        <li class="flex items-start gap-2">
                          <span class="text-emerald-500 font-black text-xs leading-none">✓</span>
                          <span>Backups automáticos en la nube</span>
                        </li>
                      }
                    </ul>
                  </div>
                </div>

                <div>
                  @if (esGratis(p)) {
                    <button
                      type="button"
                      (click)="seleccionarPlan(p)"
                      class="w-full py-3 rounded-xl bg-[#0c1424] hover:bg-slate-800 text-white font-bold text-xs transition-all cursor-pointer shadow-md"
                    >
                      Comenzar gratis
                    </button>
                  } @else if (esPopular(p.nombre)) {
                    <button
                      type="button"
                      (click)="seleccionarPlan(p)"
                      class="w-full py-3 rounded-xl bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-black text-xs transition-all cursor-pointer shadow-lg shadow-emerald-500/25"
                    >
                      Elegir {{ p.nombre }}
                    </button>
                  } @else {
                    <button
                      type="button"
                      (click)="seleccionarPlan(p)"
                      class="w-full py-3 rounded-xl bg-white border border-slate-300 hover:border-emerald-500 hover:text-emerald-600 text-slate-700 font-bold text-xs transition-all cursor-pointer"
                    >
                      Elegir {{ p.nombre }}
                    </button>
                  }
                </div>

              </div>
            }
          </div>

        </div>
      </section>

      <section id="contacto" class="scroll-mt-20 py-20 bg-[#07111e] text-white border-t border-slate-800/80">
        <div class="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 text-center space-y-6">
          <h2 class="text-3xl sm:text-4xl font-black tracking-tight">¿Listo para planificar tu producción?</h2>
          <p class="text-slate-300 max-w-2xl mx-auto">
            Crea la cuenta de tu empresa en un minuto con el plan gratuito, o inicia sesión si tu empresa ya
            trabaja con NexoMRP. Desde la consola puedes cambiar de plan cuando lo necesites.
          </p>
          <div class="flex flex-col sm:flex-row items-center justify-center gap-3">
            <a routerLink="/registro-empresa"
              class="px-7 py-3 rounded-full bg-[#27e3ab] hover:bg-[#20cf9b] text-slate-950 text-sm font-extrabold transition-colors">
              Crear mi empresa gratis
            </a>
            <a routerLink="/login"
              class="px-7 py-3 rounded-full border border-slate-600 hover:border-slate-400 text-slate-100 text-sm font-bold transition-colors">
              Iniciar sesión
            </a>
          </div>
        </div>
      </section>

      <!-- FOOTER -->
      <app-public-footer />

    </div>
  `,
})
export class LandingPage implements OnInit, AfterViewInit, OnDestroy {
  private readonly api = inject(SaasApiService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly secciones = inject(SeccionesPublicas);

  correoLead = '';
  readonly periodo = signal<'MENSUAL' | 'ANUAL'>('MENSUAL');
  readonly planes = signal<PlanSuscripcionResponse[]>([]);

  readonly features = FEATURES_DATA;
  readonly benefits = BENEFITS_DATA;

  ngOnInit(): void {
    this.cargarPlanes();
  }

  ngAfterViewInit(): void {
    this.secciones.observar();
    const fragmento = this.route.snapshot.fragment as SeccionPublica | null;
    if (fragmento) {
      // Se llega desde otra página pública con #seccion: se espera a que se pinte el contenido.
      setTimeout(() => this.secciones.desplazar(fragmento, false));
    }
  }

  ngOnDestroy(): void {
    this.secciones.dejarDeObservar();
  }

  private cargarPlanes(): void {
    this.api.getPlanes().subscribe({
      next: (planes: PlanSuscripcionResponse[]) => this.planes.set(planes),
      error: (err: unknown) => console.error('Error al cargar planes en landing:', err),
    });
  }

  comenzarConEmail(): void {
    const email = this.correoLead?.trim();
    const queryParams: Record<string, string> = {};
    if (email) queryParams['email'] = email;
    this.router.navigate(['/registro-empresa'], { queryParams });
  }

  esPopular(nombre: string): boolean {
    const n = (nombre || '').toUpperCase();
    return n.includes('INTERMEDIO') || n.includes('PROFESIONAL') || n.includes('PRO');
  }

  esGratis(p: PlanSuscripcionResponse): boolean {
    return (p.precioMensual === 0) || p.nombre.toUpperCase().includes('GRATIS') || p.nombre.toUpperCase().includes('FREE');
  }

  obtenerIcono(nombre: string): string {
    const n = (nombre || '').toUpperCase();
    if (n.includes('GRATIS') || n.includes('FREE')) return 'pi-gift';
    if (n.includes('BASICO')) return 'pi-box';
    if (n.includes('INTERMEDIO') || n.includes('PRO')) return 'pi-server';
    return 'pi-database';
  }

  obtenerDescripcion(nombre: string): string {
    const n = (nombre || '').toUpperCase();
    if (n.includes('GRATIS')) return 'Ideal para empresas pequeñas que quieren probar el sistema sin pagar.';
    if (n.includes('BASICO')) return 'Para pequeños negocios y talleres en crecimiento.';
    if (n.includes('INTERMEDIO') || n.includes('PRO')) return 'Control integral para medianas empresas de manufactura.';
    return 'Mayor capacidad para operaciones complejas y plantas industriales.';
  }

  obtenerPrecio(p: PlanSuscripcionResponse): number {
    if (this.periodo() === 'ANUAL') {
      return p.precioAnual ?? p.precioMensual * 10;
    }
    return p.precioMensual;
  }

  seleccionarPlan(plan: PlanSuscripcionResponse): void {
    this.router.navigate(['/registro-empresa'], {
      queryParams: { planId: plan.id, periodo: this.periodo() },
    });
  }
}
