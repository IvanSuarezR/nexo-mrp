import { ChangeDetectionStrategy, Component } from '@angular/core';

@Component({
  selector: 'app-hero-mockup',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="relative w-full max-w-[700px] mx-auto select-none pt-2 pb-4 flex items-center justify-center"
    >
      <!-- LAPTOP MOCKUP -->
      <div class="relative w-full max-w-[550px]">
        <!-- Pantalla (Bisel fino oscuro) -->
        <div
          class="relative rounded-t-xl border-[5px] border-[#1e2430] bg-[#0c121e] shadow-2xl overflow-hidden ring-1 ring-white/10"
        >
          <!-- Cámara webcam superior -->
          <div
            class="absolute top-1 left-1/2 -translate-x-1/2 w-1.5 h-1.5 rounded-full bg-slate-900 border border-slate-700 z-30 flex items-center justify-center"
          >
            <span class="w-0.5 h-0.5 rounded-full bg-cyan-400"></span>
          </div>

          <!-- Ventana App interna -->
          <div
            class="bg-white text-slate-800 text-[10px] min-h-[320px] grid grid-cols-12 font-sans"
          >
            <!-- Sidebar izquierda app -->
            <div
              class="col-span-3 bg-[#0c1424] text-slate-300 p-2.5 flex flex-col justify-between border-r border-slate-800"
            >
              <div class="space-y-1">
                <!-- Logo interno app -->
                <div class="flex items-center gap-1.5 px-1 py-1 mb-2">
                  <img src="logo-nexo2.png" alt="" class="h-4 w-4 object-contain" />
                  <span class="font-extrabold text-white text-[11px] tracking-tight">NexoMRP</span>
                </div>

                <div
                  class="px-2 py-1 rounded bg-[#132238] text-cyan-400 font-semibold flex items-center gap-1.5"
                >
                  <i class="pi pi-th-large text-[9px]"></i><span>Dashboard</span>
                </div>
                <div class="px-2 py-1 text-slate-400 hover:text-white flex items-center gap-1.5">
                  <i class="pi pi-box text-[9px]"></i><span>Inventario</span>
                </div>
                <div class="px-2 py-1 text-slate-400 hover:text-white flex items-center gap-1.5">
                  <i class="pi pi-building text-[9px]"></i><span>Almacenes</span>
                </div>
                <div class="px-2 py-1 text-slate-400 hover:text-white flex items-center gap-1.5">
                  <i class="pi pi-sitemap text-[9px]"></i><span>Materiales</span>
                </div>
                <div class="px-2 py-1 text-slate-400 hover:text-white flex items-center gap-1.5">
                  <i class="pi pi-cog text-[9px]"></i><span>Producción</span>
                </div>
                <div class="px-2 py-1 text-slate-400 hover:text-white flex items-center gap-1.5">
                  <i class="pi pi-calendar text-[9px]"></i><span>Planificación</span>
                </div>
                <div class="px-2 py-1 text-slate-400 hover:text-white flex items-center gap-1.5">
                  <i class="pi pi-shopping-cart text-[9px]"></i><span>Compras</span>
                </div>
                <div class="px-2 py-1 text-slate-400 hover:text-white flex items-center gap-1.5">
                  <i class="pi pi-chart-bar text-[9px]"></i><span>Reportes</span>
                </div>
              </div>

              <div
                class="px-2 py-1 text-slate-500 text-[8px] flex items-center gap-1 border-t border-slate-800/80 pt-2"
              >
                <i class="pi pi-cog text-[8px]"></i><span>Configuración</span>
              </div>
            </div>

            <!-- Panel central app -->
            <div class="col-span-9 p-3 bg-[#f8fafc] flex flex-col justify-between space-y-2">
              <!-- Barra superior con breadcrumb y usuario -->
              <div class="flex items-center justify-between pb-1.5 border-b border-slate-200">
                <span class="font-extrabold text-slate-900 text-[11px]">Resumen general</span>
                <div class="flex items-center gap-1.5 text-slate-400 text-[9px]">
                  <i class="pi pi-search"></i>
                  <i class="pi pi-bell"></i>
                  <div
                    class="w-4 h-4 rounded-full bg-slate-200 text-slate-700 flex items-center justify-center font-bold text-[8px]"
                  >
                    A
                  </div>
                </div>
              </div>

              <!-- 4 Métricas superiores -->
              <div class="grid grid-cols-4 gap-1.5">
                <div class="bg-white p-1.5 rounded-lg border border-slate-200/90 shadow-2xs">
                  <span class="text-[7px] text-slate-400 block font-medium"
                    >Total de productos</span
                  >
                  <span class="text-xs font-black text-slate-900">1,248</span>
                </div>
                <div class="bg-white p-1.5 rounded-lg border border-slate-200/90 shadow-2xs">
                  <span class="text-[7px] text-slate-400 block font-medium"
                    >Órdenes producción</span
                  >
                  <span class="text-xs font-black text-slate-900">12</span>
                </div>
                <div class="bg-white p-1.5 rounded-lg border border-slate-200/90 shadow-2xs">
                  <span class="text-[7px] text-slate-400 block font-medium">Stock total</span>
                  <span class="text-xs font-black text-slate-900">40,320 u.</span>
                </div>
                <div class="bg-white p-1.5 rounded-lg border border-slate-200/90 shadow-2xs">
                  <span class="text-[7px] text-slate-400 block font-medium">Almacenes</span>
                  <span class="text-xs font-black text-slate-900">4</span>
                </div>
              </div>

              <!-- Gráfico de curvas + Donut de stock -->
              <div class="grid grid-cols-12 gap-2">
                <!-- Curvas -->
                <div
                  class="col-span-7 bg-white p-2 rounded-lg border border-slate-200/90 shadow-2xs"
                >
                  <div class="flex justify-between items-center mb-1">
                    <span class="text-[8.5px] font-bold text-slate-700">Producción</span>
                    <span class="text-[7px] text-slate-400 font-mono">2026</span>
                  </div>
                  <svg viewBox="0 0 200 55" class="w-full h-11">
                    <line x1="0" y1="15" x2="200" y2="15" stroke="#f1f5f9" stroke-width="1" />
                    <line x1="0" y1="35" x2="200" y2="35" stroke="#f1f5f9" stroke-width="1" />
                    <path
                      d="M 5 45 Q 40 20 80 30 T 150 15 T 195 25"
                      fill="none"
                      stroke="#38bdf8"
                      stroke-width="2"
                      stroke-linecap="round"
                    />
                    <path
                      d="M 5 35 Q 50 10 90 25 T 160 30 T 195 12"
                      fill="none"
                      stroke="#06b6d4"
                      stroke-width="2"
                      stroke-linecap="round"
                    />
                  </svg>
                  <div class="flex justify-between text-[6.5px] text-slate-400 font-mono">
                    <span>Ene</span><span>Feb</span><span>Mar</span><span>Abr</span><span>May</span
                    ><span>Jun</span>
                  </div>
                </div>

                <!-- Stock por almacén (Donut) -->
                <div
                  class="col-span-5 bg-white p-2 rounded-lg border border-slate-200/90 shadow-2xs flex items-center justify-between"
                >
                  <div class="relative w-12 h-12 shrink-0">
                    <svg viewBox="0 0 36 36" class="w-12 h-12 -rotate-90">
                      <circle
                        cx="18"
                        cy="18"
                        r="14"
                        fill="none"
                        stroke="#3b82f6"
                        stroke-width="5"
                        stroke-dasharray="45 100"
                      />
                      <circle
                        cx="18"
                        cy="18"
                        r="14"
                        fill="none"
                        stroke="#38bdf8"
                        stroke-width="5"
                        stroke-dasharray="25 100"
                        stroke-dashoffset="-45"
                      />
                      <circle
                        cx="18"
                        cy="18"
                        r="14"
                        fill="none"
                        stroke="#fbbf24"
                        stroke-width="5"
                        stroke-dasharray="30 100"
                        stroke-dashoffset="-70"
                      />
                    </svg>
                  </div>
                  <div class="text-[6.5px] text-slate-500 space-y-0.5 pl-1">
                    <div class="flex items-center gap-1">
                      <span class="w-1.5 h-1.5 rounded-full bg-blue-500"></span><span>Central</span>
                    </div>
                    <div class="flex items-center gap-1">
                      <span class="w-1.5 h-1.5 rounded-full bg-sky-400"></span><span>Norte</span>
                    </div>
                    <div class="flex items-center gap-1">
                      <span class="w-1.5 h-1.5 rounded-full bg-amber-400"></span><span>Sur</span>
                    </div>
                  </div>
                </div>
              </div>

              <!-- Órdenes recientes (Tabla) -->
              <div class="bg-white p-2 rounded-lg border border-slate-200/90 shadow-2xs">
                <span class="text-[8.5px] font-bold text-slate-700 block mb-1"
                  >Órdenes recientes</span
                >
                <div class="space-y-1 text-[7.5px]">
                  <div
                    class="flex justify-between items-center text-slate-500 border-b border-slate-100 pb-0.5 font-bold"
                  >
                    <span>Código</span><span>Producto</span><span>Estado</span><span>Fecha</span>
                  </div>
                  <div class="flex justify-between items-center text-slate-600">
                    <span class="font-mono">OP-0031</span><span>Mesa de oficina</span>
                    <span class="text-[7px] font-bold text-blue-700 bg-blue-50 px-1 rounded"
                      >En proceso</span
                    >
                    <span class="text-slate-400">25/06/2026</span>
                  </div>
                  <div class="flex justify-between items-center text-slate-600">
                    <span class="font-mono">OP-0032</span><span>Silla ergonómica</span>
                    <span class="text-[7px] font-bold text-sky-700 bg-sky-50 px-1 rounded"
                      >Planificado</span
                    >
                    <span class="text-slate-400">26/06/2026</span>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- Base / Teclado metálico de la laptop con muesca central -->
        <div
          class="relative h-2.5 w-[104%] -left-[2%] bg-gradient-to-r from-[#2a3447] via-[#475569] to-[#2a3447] rounded-b-lg shadow-2xl flex items-start justify-center border-t border-slate-600"
        >
          <div class="w-12 h-1 bg-[#1e293b] rounded-b-md"></div>
        </div>
      </div>

      <!-- SMARTPHONE VERTICAL REALÍSTICO (Estilizado, proporción 9:19.5, cámara en isla) -->
      <div
        class="absolute -bottom-2 right-2 lg:-right-3 w-[156px] h-[310px] rounded-[34px] border-[6px] border-[#1e2430] bg-[#0c121e] shadow-[0_25px_50px_rgba(0,0,0,0.85)] z-30 p-1 flex flex-col ring-1 ring-white/10"
      >
        <!-- Isla / Notch de cámara -->
        <div
          class="w-12 h-2.5 bg-black rounded-full mx-auto mb-1 flex items-center justify-end px-1.5 shrink-0"
        >
          <span class="w-1 h-1 rounded-full bg-blue-500"></span>
        </div>

        <!-- Pantalla interna del móvil con scroll suave -->
        <div
          class="flex-1 rounded-[26px] bg-white text-slate-800 text-[8px] p-2.5 flex flex-col justify-between overflow-hidden"
        >
          <!-- Header app móvil -->
          <div class="flex justify-between items-center border-b border-slate-100 pb-1.5 shrink-0">
            <div class="flex items-center gap-1">
              <img src="logo-nexo2.png" alt="" class="h-3.5 w-3.5 object-contain" />
              <span class="font-bold text-[8.5px] text-slate-900">NexoMRP</span>
            </div>
            <i class="pi pi-bars text-[8.5px] text-slate-500"></i>
          </div>

          <!-- Tarjeta de pedidos -->
          <div class="space-y-0.5 pt-1">
            <span class="text-slate-400 text-[7px] block">Resumen</span>
            <div class="flex items-center justify-between">
              <span class="font-bold text-slate-700">Pedidos</span>
              <span class="font-black text-slate-900 text-[11px]">1,248</span>
            </div>
          </div>

          <!-- Tarjeta de stock -->
          <div class="bg-blue-50 border border-blue-100 rounded-lg p-1.5">
            <span class="text-[7px] text-blue-800 font-bold block">Stock Disponible</span>
            <span class="text-[10px] font-black text-blue-600 block">40,320 u.</span>
          </div>

          <!-- Gráfico de barras de rendimiento -->
          <div class="space-y-1">
            <span class="text-[7px] text-slate-400 block font-medium">Rendimiento mensual</span>
            <div class="h-10 flex items-end justify-between gap-1 px-1 bg-slate-50 rounded p-1">
              <div class="w-full bg-slate-200 rounded-t h-4"></div>
              <div class="w-full bg-slate-200 rounded-t h-6"></div>
              <div class="w-full bg-blue-500 rounded-t h-8"></div>
              <div class="w-full bg-sky-400 rounded-t h-5"></div>
              <div class="w-full bg-slate-200 rounded-t h-7"></div>
            </div>
          </div>

          <!-- Bottom navigation app móvil -->
          <div
            class="flex justify-around items-center pt-1.5 border-t border-slate-100 text-[9px] text-slate-400 shrink-0"
          >
            <i class="pi pi-home text-blue-600"></i>
            <i class="pi pi-box"></i>
            <i class="pi pi-user"></i>
          </div>

          <!-- Indicador Home táctil inferior (barra blanca/gris) -->
          <div class="w-10 h-0.5 bg-slate-300 rounded-full mx-auto mt-1 shrink-0"></div>
        </div>
      </div>
    </div>
  `,
})
export class HeroMockupComponent {}
