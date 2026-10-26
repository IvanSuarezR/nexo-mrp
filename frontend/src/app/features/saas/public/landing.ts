/* ===================================================================
   Landing Page Pública  –  landing.ts
   Diseño de alta fidelidad basado en referencia visual Nexo MRP:
   - Hero Section con gradientes ambientales, orbe difuminado y laptop realista
   - Características clave con tarjetas limpias y cajas de icono celestes
   - Módulo Multitenant con diagrama de empresas y toggles activos
   - Planes y Precios con tarjeta central destacada "Más popular"
   - Footer corporativo en azul noche #0B1528
   =================================================================== */
import {
  ChangeDetectionStrategy,
  Component,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { DecimalPipe, NgClass } from '@angular/common';
import { ButtonModule } from 'primeng/button';
import { SaasApiService } from '../data/saas-api.service';
import { PlanSuscripcionResponse } from '../data/saas.models';
import { PublicFooter } from './public-footer';

@Component({
  selector: 'app-landing',
  standalone: true,
  imports: [RouterLink, DecimalPipe, NgClass, ButtonModule, PublicFooter],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <!-- Contenedor Raíz Aislado con Fondo Suave -->
    <div class="relative w-full overflow-hidden bg-white text-slate-800 font-sans selection:bg-blue-100 selection:text-blue-900">
      
      <!-- ============================================================= -->
      <!-- SECCIÓN 1: HERO SECTION -->
      <!-- ============================================================= -->
      <section class="relative pt-10 pb-20 lg:pt-14 lg:pb-24 w-full overflow-hidden"
               style="background: linear-gradient(180deg, #eaf2ff 0%, #f5f9ff 60%, #ffffff 100%);">
        
        <div class="page-container relative">
          
          <div class="grid grid-cols-1 lg:grid-cols-12 gap-12 lg:gap-8 items-center">
            
            <!-- Columna Izquierda: Copywriting y Llamados a la Acción -->
            <div class="lg:col-span-6 text-center lg:text-left space-y-6">
              
              <!-- Badge superior píldora -->
              <div class="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full bg-blue-100/70 text-blue-700 font-semibold text-xs tracking-wide shadow-xs transition-transform hover:scale-105">
                <i class="pi pi-chart-bar text-blue-600 text-xs"></i>
                <span>Sistema MRP para una producción más inteligente</span>
              </div>

              <!-- Título Principal H1 (clamp y en 2 líneas exactas) -->
              <h1 class="font-extrabold text-slate-900 tracking-tight"
                  style="font-size: clamp(2.1rem, 3.8vw, 3.1rem); line-height: 1.15;">
                Planifica, controla y<br>
                produce con <span class="text-[#1d4ed8]">eficiencia</span>
              </h1>

              <!-- Subtítulo -->
              <p class="text-slate-600 text-sm sm:text-base max-w-xl mx-auto lg:mx-0 leading-relaxed font-normal">
                Nexo MRP te ayuda a gestionar tu producción, inventario y recursos de forma integrada, para que tomes mejores decisiones y lleves tu empresa al siguiente nivel.
              </p>

              <!-- Botones de Acción -->
              <div class="flex flex-col sm:flex-row items-center justify-center lg:justify-start gap-4 pt-1">
                <a
                  routerLink="/registro-empresa"
                  class="w-full sm:w-auto inline-flex items-center justify-center gap-2 px-6 py-3 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-semibold text-sm shadow-md shadow-blue-500/25 transition-all hover:scale-[1.02] active:scale-[0.98] no-underline"
                >
                  Comenzar ahora
                  <i class="pi pi-arrow-right text-xs"></i>
                </a>

                <a
                  routerLink="/planes"
                  class="w-full sm:w-auto inline-flex items-center justify-center gap-2 px-6 py-3 rounded-xl border border-slate-300 text-slate-700 font-medium bg-white hover:bg-slate-50 transition-colors shadow-xs text-sm hover:scale-[1.02] active:scale-[0.98] no-underline"
                >
                  <i class="pi pi-play text-blue-600 text-xs fill-current"></i>
                  Ver demo
                </a>
              </div>

              <!-- Micro-beneficios con iconos -->
              <div class="pt-3 flex flex-wrap items-center justify-center lg:justify-start gap-y-3 gap-x-6 text-xs sm:text-sm text-slate-600 font-medium">
                <span class="inline-flex items-center gap-2">
                  <i class="pi pi-shield text-blue-600 text-sm"></i>
                  Implementación rápida
                </span>
                <span class="inline-flex items-center gap-2">
                  <i class="pi pi-headphones text-blue-600 text-sm"></i>
                  Soporte especializado
                </span>
                <span class="inline-flex items-center gap-2">
                  <i class="pi pi-check-circle text-blue-600 text-sm"></i>
                  Sin complicaciones
                </span>
              </div>

            </div>

            <!-- Columna Derecha: Mockup Realista de Laptop Nexo MRP alineado al borde derecho -->
            <div class="lg:col-span-6 relative flex justify-end">
              
              <!-- Círculo decorativo de ~600px detrás de la laptop -->
              <div class="absolute -top-12 -right-8 w-[600px] h-[600px] rounded-full pointer-events-none -z-10"
                   style="background: radial-gradient(circle, rgba(37,99,235,0.25) 0%, rgba(147,197,253,0.15) 50%, transparent 70%); filter: blur(40px);"></div>

              <!-- Estructura de Laptop contenida exactamente dentro de la columna -->
              <div class="w-full max-w-xl relative">
                
                <!-- Pantalla de Laptop con Bisel Oscuro -->
                <div class="bg-slate-900 rounded-t-2xl p-2.5 shadow-2xl border border-slate-700">
                  
                  <!-- Cámara superior y bisel -->
                  <div class="flex justify-center pb-1.5">
                    <div class="w-1.5 h-1.5 rounded-full bg-slate-700"></div>
                  </div>

                  <!-- Display interior -->
                  <div class="bg-white rounded-lg overflow-hidden flex h-[310px] text-[10px]">
                    
                    <!-- Sidebar de la aplicación (Azul Oscuro Nexo) -->
                    <div class="w-28 bg-[#0F172A] text-slate-300 flex flex-col justify-between p-2.5 shrink-0">
                      <div class="space-y-3">
                        <!-- Logo interior -->
                        <div class="flex items-center gap-1.5 text-white font-bold text-xs pb-1 border-b border-slate-800">
                          <div class="w-4 h-4 rounded bg-blue-600 flex items-center justify-center text-[8px] font-black">N</div>
                          <span>NEXO</span>
                        </div>

                        <!-- Links del menú -->
                        <div class="space-y-1">
                          <div class="flex items-center gap-1.5 px-2 py-1 rounded bg-blue-600 text-white font-medium">
                            <i class="pi pi-home text-[9px]"></i>
                            <span>Inicio</span>
                          </div>
                          <div class="flex items-center gap-1.5 px-2 py-1 rounded text-slate-400 hover:text-white">
                            <i class="pi pi-calendar text-[9px]"></i>
                            <span>Planificación</span>
                          </div>
                          <div class="flex items-center gap-1.5 px-2 py-1 rounded text-slate-400 hover:text-white">
                            <i class="pi pi-cog text-[9px]"></i>
                            <span>Producción</span>
                          </div>
                          <div class="flex items-center gap-1.5 px-2 py-1 rounded text-slate-400 hover:text-white">
                            <i class="pi pi-box text-[9px]"></i>
                            <span>Inventario</span>
                          </div>
                          <div class="flex items-center gap-1.5 px-2 py-1 rounded text-slate-400 hover:text-white">
                            <i class="pi pi-list text-[9px]"></i>
                            <span>Órdenes</span>
                          </div>
                          <div class="flex items-center gap-1.5 px-2 py-1 rounded text-slate-400 hover:text-white">
                            <i class="pi pi-chart-bar text-[9px]"></i>
                            <span>Reportes</span>
                          </div>
                        </div>
                      </div>

                      <div class="text-[9px] text-slate-500 flex items-center gap-1 pt-1 border-t border-slate-800">
                        <i class="pi pi-cog text-[9px]"></i>
                        <span>Configuración</span>
                      </div>
                    </div>

                    <!-- Área principal de trabajo del Dashboard -->
                    <div class="flex-1 bg-slate-50/80 p-3 flex flex-col justify-between overflow-hidden">
                      
                      <!-- Header superior del dashboard -->
                      <div class="flex items-center justify-between pb-2 border-b border-slate-200">
                        <div>
                          <h4 class="font-bold text-slate-900 text-[11px]">Hola, Ana 👋</h4>
                          <p class="text-[9px] text-slate-400">Aquí tienes un resumen de tu producción.</p>
                        </div>
                        <div class="flex items-center gap-2">
                          <span class="text-[9px] bg-white border border-slate-200 px-2 py-0.5 rounded text-slate-600 font-medium">
                            Empresa S.A. ▾
                          </span>
                          <div class="w-5 h-5 rounded-full bg-slate-900 text-white font-bold flex items-center justify-center text-[9px]">
                            A
                          </div>
                        </div>
                      </div>

                      <!-- 4 Tarjetas de Métricas Rápidas -->
                      <div class="grid grid-cols-4 gap-2 my-1">
                        <div class="bg-white p-2 rounded-lg border border-slate-200 shadow-xs">
                          <span class="text-[8px] text-slate-400 block font-medium">Órdenes producción</span>
                          <span class="text-xs font-bold text-slate-900">12</span>
                          <span class="text-[7px] text-blue-600 font-bold block">↑ 20%</span>
                        </div>
                        <div class="bg-white p-2 rounded-lg border border-slate-200 shadow-xs">
                          <span class="text-[8px] text-slate-400 block font-medium">Stock total</span>
                          <span class="text-xs font-bold text-slate-900">8,450</span>
                          <span class="text-[7px] text-emerald-600 font-bold block">↑ 12%</span>
                        </div>
                        <div class="bg-white p-2 rounded-lg border border-slate-200 shadow-xs">
                          <span class="text-[8px] text-slate-400 block font-medium">Pedidos en espera</span>
                          <span class="text-xs font-bold text-slate-900">5</span>
                          <span class="text-[7px] text-red-500 font-bold block">↓ 40%</span>
                        </div>
                        <div class="bg-white p-2 rounded-lg border border-slate-200 shadow-xs">
                          <span class="text-[8px] text-slate-400 block font-medium">Producción en curso</span>
                          <span class="text-xs font-bold text-slate-900">3</span>
                          <span class="text-[7px] text-blue-600 font-bold block">↑ 50%</span>
                        </div>
                      </div>

                      <!-- Gráfico y Tabla lado a lado -->
                      <div class="grid grid-cols-12 gap-2 flex-1 items-stretch">
                        
                        <!-- Gráfico Plan de Producción -->
                        <div class="col-span-7 bg-white p-2.5 rounded-lg border border-slate-200 shadow-xs flex flex-col justify-between">
                          <div class="flex items-center justify-between">
                            <span class="font-bold text-[9px] text-slate-800">Plan de producción</span>
                            <span class="text-[7px] text-slate-400">■ Planificado ■ Real</span>
                          </div>
                          <div class="flex items-end justify-between h-16 px-1 pt-1">
                            <div class="w-2 bg-blue-500 rounded-t h-[40%]"></div>
                            <div class="w-2 bg-blue-600 rounded-t h-[70%]"></div>
                            <div class="w-2 bg-blue-500 rounded-t h-[60%]"></div>
                            <div class="w-2 bg-blue-600 rounded-t h-[90%]"></div>
                            <div class="w-2 bg-blue-500 rounded-t h-[75%]"></div>
                            <div class="w-2 bg-blue-600 rounded-t h-[100%]"></div>
                            <div class="w-2 bg-blue-500 rounded-t h-[80%]"></div>
                          </div>
                          <div class="flex justify-between text-[7px] text-slate-400 font-mono px-0.5">
                            <span>Lun</span><span>Mar</span><span>Mié</span><span>Jue</span><span>Vie</span><span>Sáb</span><span>Dom</span>
                          </div>
                        </div>

                        <!-- Mini tabla Órdenes Recientes -->
                        <div class="col-span-5 bg-white p-2 rounded-lg border border-slate-200 shadow-xs flex flex-col justify-between">
                          <span class="font-bold text-[9px] text-slate-800 mb-1 block">Órdenes recientes</span>
                          <div class="space-y-1 text-[7px]">
                            <div class="flex items-center justify-between bg-slate-50 p-1 rounded">
                              <span class="font-medium text-slate-700">ORD-00112</span>
                              <span class="px-1 py-0.2 rounded bg-amber-100 text-amber-700 font-bold text-[6px]">En producción</span>
                            </div>
                            <div class="flex items-center justify-between bg-slate-50 p-1 rounded">
                              <span class="font-medium text-slate-700">ORD-00111</span>
                              <span class="px-1 py-0.2 rounded bg-blue-100 text-blue-700 font-bold text-[6px]">Planificada</span>
                            </div>
                            <div class="flex items-center justify-between bg-slate-50 p-1 rounded">
                              <span class="font-medium text-slate-700">ORD-00110</span>
                              <span class="px-1 py-0.2 rounded bg-emerald-100 text-emerald-700 font-bold text-[6px]">Completada</span>
                            </div>
                          </div>
                        </div>

                      </div>

                    </div>

                  </div>

                </div>

                <!-- Base metálica y bisagra de la laptop contenida sin margen negativo -->
                <div class="h-3.5 bg-slate-800 rounded-b-xl relative shadow-xl mx-auto w-full">
                  <div class="w-16 h-1 bg-slate-700 rounded-full mx-auto mt-0.5"></div>
                </div>

                <!-- Sombra de apoyo difuminada elíptica bajo la laptop -->
                <div class="w-4/5 h-4 bg-slate-900/20 blur-md rounded-[100%] mx-auto mt-2"></div>

              </div>

            </div>

          </div>

        </div>
      </section>

      <!-- ============================================================= -->
      <!-- SECCIÓN 2: CARACTERÍSTICAS ("Todo lo que necesitas en un solo lugar") -->
      <!-- ============================================================= -->
      <section id="caracteristicas" class="py-20 w-full">
        <div class="page-container">
        
          <!-- Encabezado de Sección -->
          <div class="space-y-3 mb-14 text-left">
            <span class="text-blue-600 text-xs font-bold tracking-wider uppercase">
              CARACTERÍSTICAS
            </span>
            <h2 class="text-3xl sm:text-4xl font-extrabold text-slate-900 tracking-tight">
              Todo lo que necesitas<br>en un solo lugar
            </h2>
            <p class="text-slate-500 text-sm sm:text-base max-w-xl font-normal leading-relaxed">
              Nexo MRP integra los procesos clave de tu cadena de suministro en una plataforma simple, moderna y poderosa.
            </p>
          </div>

          <!-- Grid de 4 Tarjetas de Características -->
          <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6">
            
            <!-- Tarjeta 1: Planificación MRP -->
            <div class="bg-white p-7 flex flex-col justify-between transition-all duration-300 hover:-translate-y-1"
                 style="border: 1px solid #e6edf7; border-radius: 14px; box-shadow: 0 4px 24px rgba(15,23,42,0.05);">
              <div>
                <div class="w-14 h-14 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center text-[28px] mb-5 border border-blue-100/70">
                  <i class="pi pi-calendar"></i>
                </div>
                <h3 class="text-slate-900 font-bold text-lg mb-2">
                  Planificación MRP
                </h3>
                <p class="text-slate-500 text-sm leading-relaxed font-normal">
                  Calcula necesidades, optimiza recursos y evita quiebres de stock.
                </p>
              </div>
            </div>

            <!-- Tarjeta 2: Gestión de Almacenes -->
            <div class="bg-white p-7 flex flex-col justify-between transition-all duration-300 hover:-translate-y-1"
                 style="border: 1px solid #e6edf7; border-radius: 14px; box-shadow: 0 4px 24px rgba(15,23,42,0.05);">
              <div>
                <div class="w-14 h-14 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center text-[28px] mb-5 border border-blue-100/70">
                  <i class="pi pi-box"></i>
                </div>
                <h3 class="text-slate-900 font-bold text-lg mb-2">
                  Gestión de almacenes
                </h3>
                <p class="text-slate-500 text-sm leading-relaxed font-normal">
                  Controla tus inventarios en tiempo real y mejora la trazabilidad.
                </p>
              </div>
            </div>

            <!-- Tarjeta 3: Órdenes de Producción -->
            <div class="bg-white p-7 flex flex-col justify-between transition-all duration-300 hover:-translate-y-1"
                 style="border: 1px solid #e6edf7; border-radius: 14px; box-shadow: 0 4px 24px rgba(15,23,42,0.05);">
              <div>
                <div class="w-14 h-14 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center text-[28px] mb-5 border border-blue-100/70">
                  <i class="pi pi-chart-bar"></i>
                </div>
                <h3 class="text-slate-900 font-bold text-lg mb-2">
                  Órdenes de producción
                </h3>
                <p class="text-slate-500 text-sm leading-relaxed font-normal">
                  Organiza y da seguimiento a tus órdenes de principio a fin.
                </p>
              </div>
            </div>

            <!-- Tarjeta 4: Reportes y Análisis -->
            <div class="bg-white p-7 flex flex-col justify-between transition-all duration-300 hover:-translate-y-1"
                 style="border: 1px solid #e6edf7; border-radius: 14px; box-shadow: 0 4px 24px rgba(15,23,42,0.05);">
              <div>
                <div class="w-14 h-14 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center text-[28px] mb-5 border border-blue-100/70">
                  <i class="pi pi-chart-line"></i>
                </div>
                <h3 class="text-slate-900 font-bold text-lg mb-2">
                  Reportes y análisis
                </h3>
                <p class="text-slate-500 text-sm leading-relaxed font-normal">
                  Obtén información clave para decisiones más rápidas y precisas.
                </p>
              </div>
            </div>

          </div>
        </div>
      </section>

      <!-- ============================================================= -->
      <!-- SECCIÓN 3: MULTITENANT / SAAS ("Una plataforma, múltiples empresas") -->
      <!-- ============================================================= -->
      <section id="multitenant" class="py-20 lg:py-28 w-full relative overflow-hidden"
               style="background-color: #f5f8fd;">
        
        <div class="page-container relative">
          
          <div class="grid grid-cols-1 lg:grid-cols-12 gap-12 lg:gap-16 items-center">
            
            <!-- Columna Izquierda: Diagrama de Empresas Aisladas -->
            <div class="lg:col-span-6 relative flex items-center justify-center">
              
              <!-- Esfera detrás de la tarjeta: radial-gradient azul claro a azul #2563eb con opacidad 0.3, blur(30px) -->
              <div class="absolute -top-10 right-4 w-[340px] h-[340px] rounded-full pointer-events-none -z-10"
                   style="background: radial-gradient(circle, rgba(147,197,253,0.7) 0%, rgba(37,99,235,0.3) 60%, transparent 75%); filter: blur(30px);"></div>

              <div class="flex items-center gap-3 w-full max-w-md relative z-10">
                
                <!-- 3 Iconos de edificios a la izquierda con líneas conectoras -->
                <div class="relative flex flex-col gap-6 shrink-0 py-2">
                  <!-- Línea vertical conectora continua/discontinua -->
                  <div class="absolute left-1/2 top-5 bottom-5 w-0.5 -translate-x-1/2 border-l-2 border-dashed border-blue-200"></div>

                  <!-- Nodo 1 -->
                  <div class="relative z-10 flex items-center">
                    <div class="w-11 h-11 rounded-2xl bg-blue-50 border border-blue-100 flex items-center justify-center text-blue-600 shadow-xs">
                      <i class="pi pi-building text-lg"></i>
                    </div>
                    <div class="w-4 h-0.5 border-t-2 border-dashed border-blue-200"></div>
                  </div>

                  <!-- Nodo 2 -->
                  <div class="relative z-10 flex items-center">
                    <div class="w-11 h-11 rounded-2xl bg-blue-50 border border-blue-100 flex items-center justify-center text-blue-600 shadow-xs">
                      <i class="pi pi-building text-lg"></i>
                    </div>
                    <div class="w-4 h-0.5 border-t-2 border-dashed border-blue-200"></div>
                  </div>

                  <!-- Nodo 3 -->
                  <div class="relative z-10 flex items-center">
                    <div class="w-11 h-11 rounded-2xl bg-blue-50 border border-blue-100 flex items-center justify-center text-blue-600 shadow-xs">
                      <i class="pi pi-building text-lg"></i>
                    </div>
                    <div class="w-4 h-0.5 border-t-2 border-dashed border-blue-200"></div>
                  </div>
                </div>

                <!-- Tarjeta Blanca Central de Empresas -->
                <div class="flex-1 bg-white p-6 space-y-4"
                     style="border-radius: 16px; box-shadow: 0 10px 40px rgba(37,99,235,0.10); border: 1px solid #eef3fc;">
                  <h3 class="text-slate-900 font-bold text-sm leading-snug">
                    Varias empresas,<br>una sola plataforma
                  </h3>

                  <!-- Empresa A -->
                  <div class="flex items-center justify-between p-2.5 rounded-xl bg-slate-50 border border-slate-100">
                    <div class="flex items-center gap-2.5">
                      <div class="w-7 h-7 rounded-lg bg-blue-100 text-blue-600 flex items-center justify-center text-xs">
                        <i class="pi pi-building"></i>
                      </div>
                      <span class="text-xs font-semibold text-slate-800">Empresa A</span>
                    </div>
                    <!-- Switch activo azul -->
                    <div class="w-8 h-4.5 bg-blue-600 rounded-full flex items-center justify-end px-0.5 shadow-xs">
                      <div class="w-3.5 h-3.5 rounded-full bg-white shadow-xs"></div>
                    </div>
                  </div>

                  <!-- Empresa B -->
                  <div class="flex items-center justify-between p-2.5 rounded-xl bg-slate-50 border border-slate-100">
                    <div class="flex items-center gap-2.5">
                      <div class="w-7 h-7 rounded-lg bg-blue-100 text-blue-600 flex items-center justify-center text-xs">
                        <i class="pi pi-building"></i>
                      </div>
                      <span class="text-xs font-semibold text-slate-800">Empresa B</span>
                    </div>
                    <!-- Switch activo azul -->
                    <div class="w-8 h-4.5 bg-blue-600 rounded-full flex items-center justify-end px-0.5 shadow-xs">
                      <div class="w-3.5 h-3.5 rounded-full bg-white shadow-xs"></div>
                    </div>
                  </div>

                  <!-- Empresa C -->
                  <div class="flex items-center justify-between p-2.5 rounded-xl bg-slate-50 border border-slate-100">
                    <div class="flex items-center gap-2.5">
                      <div class="w-7 h-7 rounded-lg bg-blue-100 text-blue-600 flex items-center justify-center text-xs">
                        <i class="pi pi-building"></i>
                      </div>
                      <span class="text-xs font-semibold text-slate-800">Empresa C</span>
                    </div>
                    <!-- Switch activo azul -->
                    <div class="w-8 h-4.5 bg-blue-600 rounded-full flex items-center justify-end px-0.5 shadow-xs">
                      <div class="w-3.5 h-3.5 rounded-full bg-white shadow-xs"></div>
                    </div>
                  </div>

                </div>

              </div>

            </div>

            <!-- Columna Derecha: Beneficios de Aislamiento -->
            <div class="lg:col-span-6 space-y-5 text-left">
              <span class="text-blue-600 text-xs font-bold tracking-wider uppercase">
                MULTITENANT / SAAS
              </span>

              <h2 class="text-3xl sm:text-4xl font-extrabold text-slate-900 tracking-tight leading-tight">
                Una plataforma, múltiples empresas
              </h2>

              <p class="text-slate-500 text-sm sm:text-base leading-relaxed font-normal">
                Gestiona varias empresas del mismo sector con datos aislados y seguros. Cada cliente con su propio entorno, sin mezclar información.
              </p>

              <div class="space-y-3.5 pt-2">
                <div class="flex items-center">
                  <div class="w-5 h-5 rounded-full bg-blue-600 text-white flex items-center justify-center text-xs mr-3 shrink-0 shadow-xs">
                    <i class="pi pi-check text-[10px] font-bold"></i>
                  </div>
                  <span class="text-slate-700 font-medium text-sm">Aislamiento de datos por empresa</span>
                </div>

                <div class="flex items-center">
                  <div class="w-5 h-5 rounded-full bg-blue-600 text-white flex items-center justify-center text-xs mr-3 shrink-0 shadow-xs">
                    <i class="pi pi-check text-[10px] font-bold"></i>
                  </div>
                  <span class="text-slate-700 font-medium text-sm">Acceso seguro y controlado</span>
                </div>

                <div class="flex items-center">
                  <div class="w-5 h-5 rounded-full bg-blue-600 text-white flex items-center justify-center text-xs mr-3 shrink-0 shadow-xs">
                    <i class="pi pi-check text-[10px] font-bold"></i>
                  </div>
                  <span class="text-slate-700 font-medium text-sm">Escalable y flexible</span>
                </div>
              </div>

            </div>

          </div>

        </div>
      </section>

      <!-- ============================================================= -->
      <!-- SECCIÓN 4: PLANES Y PRECIOS -->
      <!-- ============================================================= -->
      <section id="planes" class="py-20 w-full bg-white">
        <div class="page-container">
          
          <!-- Encabezado de Planes -->
          <div class="text-center space-y-3 mb-10">
            <span class="text-blue-600 text-xs font-bold tracking-wider uppercase">
              PLANES Y PRECIOS
            </span>
            <h2 class="text-slate-900 font-extrabold text-3xl sm:text-4xl tracking-tight">
              Elige el plan que se adapta a tu empresa
            </h2>
            <p class="text-slate-500 font-normal max-w-xl mx-auto text-sm sm:text-base">
              Comienza gratis hoy mismo o elige un plan escalable según tus necesidades operativas.
            </p>
          </div>

          <!-- Switch Interactivo Facturación Mensual / Anual (Ahorra 20%) -->
          <div class="flex items-center justify-center gap-3 mb-14">
            <span
              class="text-sm font-semibold transition-colors cursor-pointer select-none"
              [class.text-blue-600]="periodo() === 'MENSUAL'"
              [class.text-slate-500]="periodo() !== 'MENSUAL'"
              (click)="setPeriodo('MENSUAL')"
            >
              Facturación Mensual
            </span>

            <button
              type="button"
              role="switch"
              [attr.aria-checked]="periodo() === 'ANUAL'"
              (click)="alternarPeriodo()"
              class="relative inline-flex h-7 w-14 shrink-0 cursor-pointer rounded-full border-2 border-transparent transition-colors duration-200 ease-in-out focus:outline-none"
              [ngClass]="periodo() === 'ANUAL' ? 'bg-blue-600' : 'bg-slate-300'"
            >
              <span
                class="pointer-events-none inline-block h-6 w-6 transform rounded-full bg-white shadow-md ring-0 transition duration-200 ease-in-out"
                [ngClass]="periodo() === 'ANUAL' ? 'translate-x-7' : 'translate-x-0'"
              ></span>
            </button>

            <div
              class="flex items-center gap-2 cursor-pointer select-none"
              (click)="setPeriodo('ANUAL')"
            >
              <span
                class="text-sm font-semibold transition-colors"
                [class.text-blue-600]="periodo() === 'ANUAL'"
                [class.text-slate-500]="periodo() !== 'ANUAL'"
              >
                Facturación Anual
              </span>
              <span class="inline-flex items-center px-2 py-0.5 rounded-full text-xs font-bold bg-emerald-100 text-emerald-800 border border-emerald-200">
                Ahorra 20%
              </span>
            </div>
          </div>

          <!-- Grid de las 4 Tarjetas Oficiales -->
          <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6 items-stretch max-w-7xl mx-auto">
            @for (plan of planesMostrados(); track plan.id) {
              <div
                class="relative bg-white p-7 flex flex-col justify-between transition-all duration-300 rounded-2xl"
                [ngClass]="{
                  'border-2 border-blue-600 shadow-[0_12px_32px_rgba(37,99,235,0.16)] lg:-translate-y-2 z-10': esMasPopular(plan),
                  'border border-slate-200/80 shadow-[0_4px_20px_rgba(15,23,42,0.04)] hover:shadow-lg': !esMasPopular(plan)
                }"
              >
                <!-- Badge "Más popular / Recomendado" para el plan Intermedio -->
                @if (esMasPopular(plan)) {
                  <div class="absolute -top-3.5 left-1/2 -translate-x-1/2 px-3.5 py-1 bg-blue-600 text-white text-[11px] font-bold rounded-full shadow-md tracking-wide uppercase">
                    Más Popular
                  </div>
                }

                <div>
                  <!-- Icono de plan en caja azul celeste -->
                  <div class="w-10 h-10 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center text-lg mb-4 border border-blue-100">
                    <i [class]="getIconoPlan(plan)"></i>
                  </div>

                  <!-- Título y descripción del plan -->
                  <h3 class="text-slate-900 font-bold text-xl mb-1.5">{{ plan.nombre }}</h3>
                  <p class="text-slate-500 text-xs mb-5 font-normal leading-relaxed min-h-[36px]">
                    {{ plan.descripcion }}
                  </p>

                  <!-- Bloque de Precio -->
                  <div class="mb-5 pb-5 border-b border-slate-100">
                    @if (esGratis(plan)) {
                      <div class="flex items-baseline gap-1">
                        <span class="text-4xl font-black text-slate-900">&#36;0</span>
                        <span class="text-slate-500 font-medium text-xs">/ siempre</span>
                      </div>
                      <p class="text-[11px] text-emerald-600 font-semibold mt-1 flex items-center gap-1">
                        <i class="pi pi-check text-[10px]"></i> Sin tarjeta requerida
                      </p>
                    } @else {
                      @if (periodo() === 'MENSUAL') {
                        <div class="flex items-baseline gap-1">
                          <span class="text-4xl font-black text-slate-900">
                            &#36;{{ plan.precioMensual | number:'1.0-0' }}
                          </span>
                          <span class="text-slate-400 font-medium text-xs">/mes</span>
                        </div>
                        <p class="text-[11px] text-slate-400 mt-1">Facturación mensual recurrente</p>
                      } @else {
                        <div class="space-y-1">
                          <div class="flex items-baseline gap-2">
                            <span class="text-4xl font-black text-slate-900">
                              &#36;{{ getPrecioEquivalenteMensual(plan) | number:'1.2-2' }}
                            </span>
                            <span class="text-slate-500 font-medium text-xs">/mes</span>
                            <span class="text-xs text-slate-400 line-through">
                              &#36;{{ plan.precioMensual | number:'1.0-0' }}
                            </span>
                          </div>
                          <p class="text-[11px] font-semibold text-blue-600">
                            &#36;{{ (plan.precioAnual || 0) | number:'1.2-2' }} facturado al año
                          </p>
                        </div>
                      }
                    }
                  </div>

                  <!-- Lista de características -->
                  <div class="space-y-2.5 text-xs text-slate-600 mb-8">
                    @for (item of plan.caracteristicas; track item) {
                      <div class="flex items-start gap-2">
                        <i class="pi pi-check text-blue-600 font-bold text-xs mt-0.5 shrink-0"></i>
                        <span class="leading-snug">{{ item }}</span>
                      </div>
                    }
                  </div>
                </div>

                <!-- Botón de acción -->
                <button
                  type="button"
                  (click)="seleccionarPlan(plan.id)"
                  class="w-full py-2.5 px-4 rounded-xl font-semibold text-xs sm:text-sm transition-all cursor-pointer text-center"
                  [ngClass]="{
                    'bg-blue-600 hover:bg-blue-700 text-white shadow-md shadow-blue-500/25': esMasPopular(plan) || esGratis(plan),
                    'border border-blue-600 text-blue-600 hover:bg-blue-50': !esMasPopular(plan) && !esGratis(plan)
                  }"
                >
                  @if (esGratis(plan)) {
                    Comenzar gratis
                  } @else {
                    Elegir {{ plan.nombre }}
                  }
                </button>

              </div>
            }
          </div>

        </div>
      </section>

      <!-- ============================================================= -->
      <!-- SECCIÓN 5: FOOTER PROFESIONAL CORPORATIVO (#0a1a3a) -->
      <!-- ============================================================= -->
      <app-public-footer />

    </div>
  `,
})
export class LandingPage implements OnInit {
  private readonly api = inject(SaasApiService);
  private readonly router = inject(Router);

  readonly year = new Date().getFullYear();
  readonly periodo = signal<'MENSUAL' | 'ANUAL'>('MENSUAL');

  // Fallback exhaustivo de los 4 planes oficiales según el backend
  private readonly planesOficialesFallback: PlanSuscripcionResponse[] = [
    {
      id: 1,
      nombre: 'GRATIS',
      descripcion: 'Para microempresas que inician su digitalización sin costo.',
      precioMensual: 0,
      precioAnual: 0,
      maxUsuarios: 2,
      maxArticulos: 50,
      maxAlmacenes: 1,
      backupsAutomaticos: false,
      reportesVozIa: false,
      caracteristicas: [
        'Hasta 2 usuarios',
        'Hasta 50 artículos y 1 almacén',
        'Cálculo MRP básico',
        'Soporte comunitario',
        'Permanente sin tarjeta bancaria',
      ],
    },
    {
      id: 2,
      nombre: 'BASICO',
      descripcion: 'Para pequeños talleres con control de stock y producción.',
      precioMensual: 9,
      precioAnual: 86.4,
      maxUsuarios: 5,
      maxArticulos: 300,
      maxAlmacenes: 2,
      backupsAutomaticos: false,
      reportesVozIa: false,
      caracteristicas: [
        'Hasta 5 usuarios',
        'Hasta 300 artículos y 2 almacenes',
        'Gestión de BOM y órdenes',
        'Soporte por correo electrónico',
      ],
    },
    {
      id: 3,
      nombre: 'INTERMEDIO',
      descripcion: 'Para empresas en crecimiento con múltiples almacenes y pronósticos.',
      precioMensual: 19,
      precioAnual: 182.4,
      maxUsuarios: 15,
      maxArticulos: 1500,
      maxAlmacenes: 5,
      backupsAutomaticos: true,
      reportesVozIa: false,
      caracteristicas: [
        'Hasta 15 usuarios',
        'Hasta 1500 artículos y 5 almacenes',
        'MRP completo con pegging y ATP',
        'Copias de seguridad automáticas',
        'Soporte prioritario',
      ],
    },
    {
      id: 4,
      nombre: 'AVANZADO',
      descripcion: 'Para plantas de manufactura a gran escala y reportes de voz con IA.',
      precioMensual: 35,
      precioAnual: 336,
      maxUsuarios: 50,
      maxArticulos: 10000,
      maxAlmacenes: 20,
      backupsAutomaticos: true,
      reportesVozIa: true,
      caracteristicas: [
        'Hasta 50 usuarios',
        'Hasta 10,000 artículos y 20 almacenes',
        'Reportes inteligentes y voz con IA',
        'Backups automáticos en la nube',
        'SLA 99.9% y atención 24/7',
      ],
    },
  ];

  readonly planesMostrados = signal<PlanSuscripcionResponse[]>(this.planesOficialesFallback);

  ngOnInit(): void {
    this.cargarPlanesBackend();
  }

  private cargarPlanesBackend(): void {
    this.api.getPlanes().subscribe({
      next: (data: PlanSuscripcionResponse[]) => {
        if (data && data.length > 0) {
          this.planesMostrados.set(data);
        }
      },
      error: () => {
        // Mantiene el fallback oficial
      },
    });
  }

  alternarPeriodo(): void {
    this.periodo.update((p) => (p === 'MENSUAL' ? 'ANUAL' : 'MENSUAL'));
  }

  setPeriodo(p: 'MENSUAL' | 'ANUAL'): void {
    this.periodo.set(p);
  }

  esGratis(plan: PlanSuscripcionResponse): boolean {
    return plan.nombre.toUpperCase() === 'GRATIS' || plan.precioMensual === 0;
  }

  esMasPopular(plan: PlanSuscripcionResponse): boolean {
    const nombre = plan.nombre.toUpperCase();
    return nombre.includes('INTERMEDIO');
  }

  getIconoPlan(plan: PlanSuscripcionResponse): string {
    const nombre = plan.nombre.toUpperCase();
    if (nombre.includes('GRATIS')) return 'pi pi-heart';
    if (nombre.includes('BASICO')) return 'pi pi-comment';
    if (nombre.includes('INTERMEDIO')) return 'pi pi-building';
    return 'pi pi-chart-line';
  }

  getPrecioEquivalenteMensual(plan: PlanSuscripcionResponse): number {
    if (this.esGratis(plan)) return 0;
    if (plan.precioAnual && plan.precioAnual > 0) {
      return Number((plan.precioAnual / 12).toFixed(2));
    }
    return Number((plan.precioMensual * 0.8).toFixed(2));
  }

  seleccionarPlan(planId: number): void {
    void this.router.navigate(['/registro-empresa'], {
      queryParams: {
        planId,
        plan: planId,
        periodo: this.periodo(),
      },
    });
  }
}
