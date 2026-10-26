/* ===================================================================
   Página /registro-empresa  –  registro-empresa.ts
   Rediseño visual de alta fidelidad según referencia exacta:
   - Layout 2 columnas en .page-container sobre degradado azul suave
   - Columna izquierda: Badge, Título, 3 beneficios y 3D glass cards
   - Columna derecha: Stepper 3 pasos (Empresa, Administrador, Confirmación),
     campos con bordes #d6e4f5, selectores estilizados y caja informativa
   =================================================================== */
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  OnInit,
  signal,
  viewChild,
} from '@angular/core';
import {
  AbstractControl,
  FormBuilder,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { DecimalPipe, NgClass } from '@angular/common';
import { MessageService } from 'primeng/api';

import { SaasApiService } from '../data/saas-api.service';
import { PlanSuscripcionResponse, RegistroEmpresaRequest } from '../data/saas.models';
import { PagoSaasComponent } from '../shared/pago-saas';
import { AuthService } from '@core/auth/auth.service';

/** Validador: contraseña y confirmación deben coincidir */
const passwordMatchValidator: ValidatorFn = (group: AbstractControl): ValidationErrors | null => {
  const pass = group.get('adminPassword')?.value as string;
  const confirm = group.get('adminPasswordConfirm')?.value as string;
  return pass && confirm && pass !== confirm ? { passwordMismatch: true } : null;
};

@Component({
  selector: 'app-registro-empresa',
  standalone: true,
  imports: [DecimalPipe, NgClass, PagoSaasComponent, ReactiveFormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <!-- Contenedor Principal con Fondo Degradado Azul Suave -->
    <div
      class="flex-1 w-full relative overflow-hidden py-12 lg:py-16"
      style="background: linear-gradient(180deg, #eaf3ff 0%, #f5f9ff 100%);"
    >
      <!-- Forma difuminada en la esquina superior izquierda -->
      <div
        class="absolute -top-20 -left-20 w-[550px] h-[550px] rounded-full pointer-events-none -z-10"
        style="background: radial-gradient(circle, rgba(186,230,253,0.7) 0%, rgba(219,234,254,0.3) 60%, transparent 80%); filter: blur(50px);"
      ></div>

      <!-- Wrapper global alineado con el Header -->
      <div class="page-container relative z-10">
        <div class="grid grid-cols-1 lg:grid-cols-12 gap-10 lg:gap-12 items-start">
          <!-- ========================================================= -->
          <!-- COLUMNA IZQUIERDA: INFORMACIÓN Y PROPUESTA DE VALOR       -->
          <!-- ========================================================= -->
          <div class="lg:col-span-5 flex flex-col justify-start text-left">
            <!-- Badge superior píldora -->
            <div
              class="inline-flex items-center gap-2 px-4 py-1.5 rounded-full bg-blue-100/70 text-blue-700 text-sm font-semibold w-fit mb-5 shadow-xs"
            >
              <i class="pi pi-building text-blue-600 text-sm"></i>
              <span>Registro de empresa</span>
            </div>

            <!-- Título Principal en 2 líneas -->
            <h1
              class="font-extrabold text-[#0a1a3a] tracking-tight leading-[1.12]"
              style="font-size: clamp(2.25rem, 3.6vw, 3.25rem);"
            >
              Tu empresa,<br />
              en <span class="text-blue-600">Nexo MRP</span>
            </h1>

            <!-- Párrafo descriptivo -->
            <p
              class="mt-5 max-w-[440px] text-base lg:text-lg text-slate-600 leading-relaxed font-normal"
            >
              Comienza hoy a gestionar tu producción, inventario y recursos de forma inteligente.
              Crea tu empresa y accede a todas las herramientas del sistema.
            </p>

            <!-- Lista de 3 Beneficios Clave con círculos degradados -->
            <div class="mt-8 space-y-6">
              <!-- Beneficio 1: Multiempresa -->
              <div class="flex items-start gap-4">
                <div
                  class="w-14 h-14 rounded-full bg-gradient-to-br from-blue-50 to-blue-100 shadow-[0_6px_16px_rgba(37,99,235,0.12)] border border-blue-100/70 flex items-center justify-center shrink-0 text-blue-600 text-2xl"
                >
                  <i class="pi pi-building"></i>
                </div>
                <div>
                  <h3 class="text-sm font-semibold text-[#0a1a3a]">Multiempresa y multitenant</h3>
                  <p class="text-[13px] text-slate-500 leading-snug max-w-[260px] mt-0.5">
                    Cada empresa en su propio entorno, segura y aislada.
                  </p>
                </div>
              </div>

              <!-- Beneficio 2: Datos protegidos -->
              <div class="flex items-start gap-4">
                <div
                  class="w-14 h-14 rounded-full bg-gradient-to-br from-blue-50 to-blue-100 shadow-[0_6px_16px_rgba(37,99,235,0.12)] border border-blue-100/70 flex items-center justify-center shrink-0 text-blue-600 text-2xl"
                >
                  <i class="pi pi-shield"></i>
                </div>
                <div>
                  <h3 class="text-sm font-semibold text-[#0a1a3a]">Datos protegidos</h3>
                  <p class="text-[13px] text-slate-500 leading-snug max-w-[260px] mt-0.5">
                    Tu información siempre segura y bajo tu control.
                  </p>
                </div>
              </div>

              <!-- Beneficio 3: Implementación rápida -->
              <div class="flex items-start gap-4">
                <div
                  class="w-14 h-14 rounded-full bg-gradient-to-br from-blue-50 to-blue-100 shadow-[0_6px_16px_rgba(37,99,235,0.12)] border border-blue-100/70 flex items-center justify-center shrink-0 text-blue-600 text-2xl"
                >
                  <i class="pi pi-bolt"></i>
                </div>
                <div>
                  <h3 class="text-sm font-semibold text-[#0a1a3a]">Implementación rápida</h3>
                  <p class="text-[13px] text-slate-500 leading-snug max-w-[260px] mt-0.5">
                    Configura tu empresa y empieza a trabajar en minutos.
                  </p>
                </div>
              </div>
            </div>

            <!-- ======================================================= -->
            <!-- ILUSTRACIÓN 3D GLASSMORPHISM DE EMPRESAS                -->
            <!-- ======================================================= -->
            <div class="hidden lg:block mt-12 relative w-full max-w-[420px] h-56 select-none">
              <!-- Elipse luminosa de soporte en la base -->
              <div
                class="absolute bottom-4 left-1/2 -translate-x-1/2 w-80 h-16 rounded-[100%] border border-blue-300/40 pointer-events-none"
                style="background: radial-gradient(ellipse at center, rgba(37,99,235,0.18) 0%, transparent 70%); box-shadow: 0 0 25px rgba(56,189,248,0.25);"
              >
                <!-- Puntos brillantes sobre la elipse -->
                <div
                  class="absolute -top-1 left-8 w-2 h-2 rounded-full bg-blue-500 shadow-[0_0_8px_#38bdf8]"
                ></div>
                <div
                  class="absolute -bottom-1 right-10 w-2 h-2 rounded-full bg-blue-500 shadow-[0_0_8px_#38bdf8]"
                ></div>
              </div>

              <!-- Capas y Tarjetas en Perspectiva -->
              <div class="relative w-full h-full flex items-center justify-center">
                <!-- Tarjeta Izquierda (Empresa A) -->
                <div
                  class="absolute -left-2 bottom-10 w-36 p-3.5 rounded-2xl bg-white/75 backdrop-blur-md border border-white/80 shadow-[0_12px_24px_rgba(37,99,235,0.08)] transform -rotate-6 scale-95 opacity-85 z-0 transition-transform duration-300 hover:scale-100"
                >
                  <div
                    class="w-8 h-8 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center text-sm mb-2"
                  >
                    <i class="pi pi-building"></i>
                  </div>
                  <span class="text-xs font-bold text-slate-700 block">Empresa A</span>
                  <div class="w-12 h-1 bg-slate-200/80 rounded-full mt-1.5"></div>
                </div>

                <!-- Tarjeta Derecha (Empresa B) -->
                <div
                  class="absolute -right-2 bottom-10 w-36 p-3.5 rounded-2xl bg-white/75 backdrop-blur-md border border-white/80 shadow-[0_12px_24px_rgba(37,99,235,0.08)] transform rotate-6 scale-95 opacity-85 z-0 transition-transform duration-300 hover:scale-100"
                >
                  <div
                    class="w-8 h-8 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center text-sm mb-2"
                  >
                    <i class="pi pi-building"></i>
                  </div>
                  <span class="text-xs font-bold text-slate-700 block">Empresa B</span>
                  <div class="w-12 h-1 bg-slate-200/80 rounded-full mt-1.5"></div>
                </div>

                <!-- Tarjeta Central ("Tu empresa" con botón +) Flotante -->
                <div
                  class="relative z-10 w-44 p-4 rounded-2xl bg-white/95 backdrop-blur-lg border border-blue-100 shadow-[0_20px_40px_rgba(37,99,235,0.14)] animate-pulse-subtle"
                >
                  <div
                    class="w-10 h-10 rounded-xl bg-blue-600 text-white flex items-center justify-center text-lg mb-2 shadow-md shadow-blue-500/30"
                  >
                    <i class="pi pi-building"></i>
                  </div>
                  <span class="text-sm font-bold text-[#0a1a3a] block">Tu empresa</span>
                  <div class="w-20 h-1.5 bg-blue-100 rounded-full mt-1.5"></div>

                  <!-- Botón circular azul "+" en esquina inferior derecha -->
                  <div
                    class="absolute -bottom-2.5 -right-2.5 w-7 h-7 rounded-full bg-blue-600 text-white flex items-center justify-center text-xs shadow-lg shadow-blue-500/40 border-2 border-white cursor-pointer transition-transform hover:scale-110"
                  >
                    <i class="pi pi-plus text-[10px] font-black"></i>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <!-- ========================================================= -->
          <!-- COLUMNA DERECHA: TARJETA DEL FORMULARIO Y STEPPER         -->
          <!-- ========================================================= -->
          <div class="lg:col-span-7 w-full">
            <!-- Tarjeta Blanca Principal -->
            <div
              class="bg-white rounded-2xl p-7 sm:p-9 lg:p-11 border border-slate-100 shadow-[0_20px_60px_rgba(37,99,235,0.08),0_2px_6px_rgba(15,23,42,0.04)] text-left"
            >
              <!-- STEPPER DE 3 PASOS -->
              <div
                class="flex items-center justify-between pb-7 border-b border-slate-100"
                role="tablist"
              >
                <!-- Paso 1 -->
                <div
                  class="flex items-center gap-2.5 sm:gap-3"
                  [attr.aria-current]="paso() === 0 ? 'step' : null"
                >
                  <div
                    class="w-10 h-10 sm:w-11 sm:h-11 rounded-full flex items-center justify-center font-bold text-sm transition-all"
                    [ngClass]="{
                      'bg-blue-600 text-white shadow-md shadow-blue-500/30': paso() === 0,
                      'bg-blue-600 text-white': paso() > 0,
                      'bg-slate-100 text-slate-700': paso() < 0,
                    }"
                  >
                    @if (paso() > 0) {
                      <i class="pi pi-check text-xs font-bold"></i>
                    } @else {
                      <span>1</span>
                    }
                  </div>
                  <span
                    class="text-xs sm:text-sm font-semibold transition-colors"
                    [ngClass]="
                      paso() === 0 ? 'text-blue-600' : 'text-slate-500 hidden sm:inline-block'
                    "
                  >
                    Información de la empresa
                  </span>
                </div>

                <!-- Conector 1-2 -->
                <div
                  class="flex-1 h-px bg-gradient-to-r from-transparent via-slate-200 to-transparent mx-2 sm:mx-4"
                ></div>

                <!-- Paso 2 -->
                <div
                  class="flex items-center gap-2.5 sm:gap-3"
                  [attr.aria-current]="paso() === 1 ? 'step' : null"
                >
                  <div
                    class="w-10 h-10 sm:w-11 sm:h-11 rounded-full flex items-center justify-center font-bold text-sm transition-all"
                    [ngClass]="{
                      'bg-blue-600 text-white shadow-md shadow-blue-500/30': paso() === 1,
                      'bg-blue-600 text-white': paso() > 1,
                      'bg-slate-100 text-slate-700': paso() < 1,
                    }"
                  >
                    @if (paso() > 1) {
                      <i class="pi pi-check text-xs font-bold"></i>
                    } @else {
                      <span>2</span>
                    }
                  </div>
                  <span
                    class="text-xs sm:text-sm font-semibold transition-colors"
                    [ngClass]="
                      paso() === 1 ? 'text-blue-600' : 'text-slate-500 hidden sm:inline-block'
                    "
                  >
                    Administrador
                  </span>
                </div>

                <!-- Conector 2-3 -->
                <div
                  class="flex-1 h-px bg-gradient-to-r from-transparent via-slate-200 to-transparent mx-2 sm:mx-4"
                ></div>

                <!-- Paso 3 -->
                <div
                  class="flex items-center gap-2.5 sm:gap-3"
                  [attr.aria-current]="paso() === 2 ? 'step' : null"
                >
                  <div
                    class="w-10 h-10 sm:w-11 sm:h-11 rounded-full flex items-center justify-center font-bold text-sm transition-all"
                    [ngClass]="{
                      'bg-blue-600 text-white shadow-md shadow-blue-500/30': paso() === 2,
                      'bg-slate-100 text-slate-700': paso() < 2,
                    }"
                  >
                    <span>3</span>
                  </div>
                  <span
                    class="text-xs sm:text-sm font-semibold transition-colors"
                    [ngClass]="
                      paso() === 2 ? 'text-blue-600' : 'text-slate-500 hidden sm:inline-block'
                    "
                  >
                    Confirmación
                  </span>
                </div>
              </div>

              <!-- Encabezado de la Tarjeta -->
              <div class="mt-7 mb-6">
                <h2 class="text-2xl sm:text-[28px] font-bold text-[#0a1a3a] tracking-tight">
                  @switch (paso()) {
                    @case (0) {
                      Registro de empresa
                    }
                    @case (1) {
                      Datos del administrador
                    }
                    @case (2) {
                      Confirmación y activación
                    }
                  }
                </h2>
                <p class="text-xs sm:text-[15px] text-slate-500 mt-1 font-normal">
                  @switch (paso()) {
                    @case (0) {
                      Completa la información de tu empresa para crear tu espacio en Nexo MRP.
                    }
                    @case (1) {
                      Configura el usuario principal con permisos de administración general.
                    }
                    @case (2) {
                      Revisa los datos de tu empresa antes de finalizar el registro.
                    }
                  }
                </p>
              </div>

              <!-- Mensaje de Error del Servidor -->
              @if (errorMsg()) {
                <div
                  class="mb-6 p-4 rounded-xl bg-red-50 border border-red-200 text-red-600 text-xs sm:text-sm flex items-center gap-2.5"
                >
                  <i class="pi pi-times-circle text-red-500 text-base shrink-0"></i>
                  <span>{{ errorMsg() }}</span>
                </div>
              }

              <!-- FORMULARIO REACTIVO -->
              <form [formGroup]="empresaForm">
                <!-- =================================================== -->
                <!-- PASO 1: INFORMACIÓN DE LA EMPRESA                   -->
                <!-- =================================================== -->
                @if (paso() === 0) {
                  <div
                    class="grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-5 animate-in fade-in duration-200"
                  >
                    <!-- 1. Nombre de la empresa * -->
                    <div>
                      <label
                        for="razonSocial"
                        class="text-xs sm:text-sm font-medium text-slate-700 mb-1.5 block"
                      >
                        Nombre de la empresa <span class="text-red-500">*</span>
                      </label>
                      <input
                        id="razonSocial"
                        type="text"
                        formControlName="razonSocial"
                        placeholder="Ej. Industrial S.A."
                        class="h-11 w-full rounded-lg border border-[#d6e4f5] bg-white px-4 text-xs sm:text-sm text-slate-800 placeholder:text-slate-400 focus:border-blue-600 focus:ring-4 focus:ring-blue-600/15 focus:outline-none transition"
                        [ngClass]="{
                          'border-red-400': f['razonSocial'].invalid && f['razonSocial'].touched,
                        }"
                      />
                      @if (f['razonSocial'].invalid && f['razonSocial'].touched) {
                        <span class="text-xs text-red-500 mt-1 block"
                          >El nombre de la empresa es obligatorio.</span
                        >
                      }
                    </div>

                    <!-- 2. RUC / NIT * -->
                    <div>
                      <label
                        for="nit"
                        class="text-xs sm:text-sm font-medium text-slate-700 mb-1.5 block"
                      >
                        RUC / NIT <span class="text-red-500">*</span>
                      </label>
                      <input
                        id="nit"
                        type="text"
                        formControlName="nit"
                        placeholder="Ej. 123456789"
                        class="h-11 w-full rounded-lg border border-[#d6e4f5] bg-white px-4 text-xs sm:text-sm text-slate-800 placeholder:text-slate-400 focus:border-blue-600 focus:ring-4 focus:ring-blue-600/15 focus:outline-none transition"
                        [ngClass]="{ 'border-red-400': f['nit'].invalid && f['nit'].touched }"
                      />
                      @if (f['nit'].invalid && f['nit'].touched) {
                        <span class="text-xs text-red-500 mt-1 block"
                          >El RUC o NIT es obligatorio.</span
                        >
                      }
                    </div>

                    <!-- 3. Sector * -->
                    <div>
                      <label
                        for="tipoRubro"
                        class="text-xs sm:text-sm font-medium text-slate-700 mb-1.5 block"
                      >
                        Sector <span class="text-red-500">*</span>
                      </label>
                      <div class="relative">
                        <select
                          id="tipoRubro"
                          formControlName="tipoRubro"
                          class="h-11 w-full rounded-lg border border-[#d6e4f5] bg-white px-4 pr-10 text-xs sm:text-sm text-slate-800 appearance-none focus:border-blue-600 focus:ring-4 focus:ring-blue-600/15 focus:outline-none transition cursor-pointer"
                        >
                          <option value="" disabled>Selecciona un sector</option>
                          <option value="MANUFACTURA">Manufactura e Industrial</option>
                          <option value="ALIMENTOS">Alimentos y Bebidas</option>
                          <option value="METALMECANICA">Metalmecánica</option>
                          <option value="TEXTIL">Textil y Calzado</option>
                          <option value="QUIMICA">Química y Farmacéutica</option>
                          <option value="DISTRIBUCION">Comercio y Distribución</option>
                          <option value="OTRO">Otro sector</option>
                        </select>
                        <i
                          class="pi pi-chevron-down text-slate-400 text-xs absolute right-4 top-1/2 -translate-y-1/2 pointer-events-none"
                        ></i>
                      </div>
                    </div>

                    <!-- 4. País * -->
                    <div>
                      <label
                        for="pais"
                        class="text-xs sm:text-sm font-medium text-slate-700 mb-1.5 block"
                      >
                        País <span class="text-red-500">*</span>
                      </label>
                      <div class="relative">
                        <select
                          id="pais"
                          formControlName="pais"
                          class="h-11 w-full rounded-lg border border-[#d6e4f5] bg-white px-4 pr-10 text-xs sm:text-sm text-slate-800 appearance-none focus:border-blue-600 focus:ring-4 focus:ring-blue-600/15 focus:outline-none transition cursor-pointer"
                        >
                          <option value="" disabled>Selecciona un país</option>
                          <option value="Bolivia">Bolivia</option>
                          <option value="Perú">Perú</option>
                          <option value="Chile">Chile</option>
                          <option value="Argentina">Argentina</option>
                          <option value="Colombia">Colombia</option>
                          <option value="México">México</option>
                          <option value="España">España</option>
                          <option value="Otro">Otro país</option>
                        </select>
                        <i
                          class="pi pi-chevron-down text-slate-400 text-xs absolute right-4 top-1/2 -translate-y-1/2 pointer-events-none"
                        ></i>
                      </div>
                    </div>

                    <!-- 5. Dirección de la empresa * -->
                    <div class="sm:col-span-2">
                      <label
                        for="direccion"
                        class="text-xs sm:text-sm font-medium text-slate-700 mb-1.5 block"
                      >
                        Dirección de la empresa <span class="text-red-500">*</span>
                      </label>
                      <input
                        id="direccion"
                        type="text"
                        formControlName="direccion"
                        placeholder="Ej. Av. Principal 123, Ciudad"
                        class="h-11 w-full rounded-lg border border-[#d6e4f5] bg-white px-4 text-xs sm:text-sm text-slate-800 placeholder:text-slate-400 focus:border-blue-600 focus:ring-4 focus:ring-blue-600/15 focus:outline-none transition"
                        [ngClass]="{
                          'border-red-400': f['direccion'].invalid && f['direccion'].touched,
                        }"
                      />
                      @if (f['direccion'].invalid && f['direccion'].touched) {
                        <span class="text-xs text-red-500 mt-1 block"
                          >La dirección es obligatoria.</span
                        >
                      }
                    </div>

                    <!-- 6. Ciudad * -->
                    <div>
                      <label
                        for="ciudad"
                        class="text-xs sm:text-sm font-medium text-slate-700 mb-1.5 block"
                      >
                        Ciudad <span class="text-red-500">*</span>
                      </label>
                      <input
                        id="ciudad"
                        type="text"
                        formControlName="ciudad"
                        placeholder="Ej. La Paz"
                        class="h-11 w-full rounded-lg border border-[#d6e4f5] bg-white px-4 text-xs sm:text-sm text-slate-800 placeholder:text-slate-400 focus:border-blue-600 focus:ring-4 focus:ring-blue-600/15 focus:outline-none transition"
                        [ngClass]="{ 'border-red-400': f['ciudad'].invalid && f['ciudad'].touched }"
                      />
                      @if (f['ciudad'].invalid && f['ciudad'].touched) {
                        <span class="text-xs text-red-500 mt-1 block"
                          >La ciudad es obligatoria.</span
                        >
                      }
                    </div>

                    <!-- 7. Zona horaria * -->
                    <div>
                      <label
                        for="zonaHoraria"
                        class="text-xs sm:text-sm font-medium text-slate-700 mb-1.5 block"
                      >
                        Zona horaria <span class="text-red-500">*</span>
                      </label>
                      <div class="relative">
                        <select
                          id="zonaHoraria"
                          formControlName="zonaHoraria"
                          class="h-11 w-full rounded-lg border border-[#d6e4f5] bg-white px-4 pr-10 text-xs sm:text-sm text-slate-800 appearance-none focus:border-blue-600 focus:ring-4 focus:ring-blue-600/15 focus:outline-none transition cursor-pointer"
                        >
                          <option value="(GMT-04:00) La Paz">(GMT-04:00) La Paz</option>
                          <option value="(GMT-05:00) Lima / Bogotá">
                            (GMT-05:00) Lima / Bogotá
                          </option>
                          <option value="(GMT-03:00) Buenos Aires / Santiago">
                            (GMT-03:00) Buenos Aires / Santiago
                          </option>
                          <option value="(GMT-06:00) Ciudad de México">
                            (GMT-06:00) Ciudad de México
                          </option>
                          <option value="(GMT+01:00) Madrid">(GMT+01:00) Madrid</option>
                        </select>
                        <i
                          class="pi pi-chevron-down text-slate-400 text-xs absolute right-4 top-1/2 -translate-y-1/2 pointer-events-none"
                        ></i>
                      </div>
                    </div>
                  </div>
                }

                <!-- =================================================== -->
                <!-- PASO 2: DATOS DEL ADMINISTRADOR                     -->
                <!-- =================================================== -->
                @if (paso() === 1) {
                  <div
                    class="grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-5 animate-in fade-in duration-200"
                  >
                    <!-- Nombre * -->
                    <div>
                      <label
                        for="adminNombre"
                        class="text-xs sm:text-sm font-medium text-slate-700 mb-1.5 block"
                      >
                        Nombre <span class="text-red-500">*</span>
                      </label>
                      <input
                        id="adminNombre"
                        type="text"
                        formControlName="adminNombre"
                        placeholder="Ej. Juan"
                        class="h-11 w-full rounded-lg border border-[#d6e4f5] bg-white px-4 text-xs sm:text-sm text-slate-800 placeholder:text-slate-400 focus:border-blue-600 focus:ring-4 focus:ring-blue-600/15 focus:outline-none transition"
                        [ngClass]="{
                          'border-red-400': f['adminNombre'].invalid && f['adminNombre'].touched,
                        }"
                      />
                      @if (f['adminNombre'].invalid && f['adminNombre'].touched) {
                        <span class="text-xs text-red-500 mt-1 block"
                          >El nombre es obligatorio.</span
                        >
                      }
                    </div>

                    <!-- Apellido * -->
                    <div>
                      <label
                        for="adminApellido"
                        class="text-xs sm:text-sm font-medium text-slate-700 mb-1.5 block"
                      >
                        Apellido <span class="text-red-500">*</span>
                      </label>
                      <input
                        id="adminApellido"
                        type="text"
                        formControlName="adminApellido"
                        placeholder="Ej. Pérez"
                        class="h-11 w-full rounded-lg border border-[#d6e4f5] bg-white px-4 text-xs sm:text-sm text-slate-800 placeholder:text-slate-400 focus:border-blue-600 focus:ring-4 focus:ring-blue-600/15 focus:outline-none transition"
                        [ngClass]="{
                          'border-red-400':
                            f['adminApellido'].invalid && f['adminApellido'].touched,
                        }"
                      />
                      @if (f['adminApellido'].invalid && f['adminApellido'].touched) {
                        <span class="text-xs text-red-500 mt-1 block"
                          >El apellido es obligatorio.</span
                        >
                      }
                    </div>

                    <!-- Correo electrónico * -->
                    <div class="sm:col-span-2">
                      <label
                        for="adminEmail"
                        class="text-xs sm:text-sm font-medium text-slate-700 mb-1.5 block"
                      >
                        Correo electrónico del administrador <span class="text-red-500">*</span>
                      </label>
                      <input
                        id="adminEmail"
                        type="email"
                        formControlName="adminEmail"
                        placeholder="admin@empresa.com"
                        class="h-11 w-full rounded-lg border border-[#d6e4f5] bg-white px-4 text-xs sm:text-sm text-slate-800 placeholder:text-slate-400 focus:border-blue-600 focus:ring-4 focus:ring-blue-600/15 focus:outline-none transition"
                        [ngClass]="{
                          'border-red-400': f['adminEmail'].invalid && f['adminEmail'].touched,
                        }"
                      />
                      @if (f['adminEmail'].invalid && f['adminEmail'].touched) {
                        <span class="text-xs text-red-500 mt-1 block"
                          >Ingresa un correo electrónico válido.</span
                        >
                      }
                    </div>

                    <!-- Contraseña * -->
                    <div>
                      <label
                        for="adminPassword"
                        class="text-xs sm:text-sm font-medium text-slate-700 mb-1.5 block"
                      >
                        Contraseña <span class="text-red-500">*</span> (mín. 8 caracteres)
                      </label>
                      <input
                        id="adminPassword"
                        type="password"
                        formControlName="adminPassword"
                        placeholder="••••••••"
                        class="h-11 w-full rounded-lg border border-[#d6e4f5] bg-white px-4 text-xs sm:text-sm text-slate-800 placeholder:text-slate-400 focus:border-blue-600 focus:ring-4 focus:ring-blue-600/15 focus:outline-none transition"
                        [ngClass]="{
                          'border-red-400':
                            f['adminPassword'].invalid && f['adminPassword'].touched,
                        }"
                      />
                      @if (f['adminPassword'].invalid && f['adminPassword'].touched) {
                        <span class="text-xs text-red-500 mt-1 block">Mínimo 8 caracteres.</span>
                      }
                    </div>

                    <!-- Confirmar Contraseña * -->
                    <div>
                      <label
                        for="adminPasswordConfirm"
                        class="text-xs sm:text-sm font-medium text-slate-700 mb-1.5 block"
                      >
                        Confirmar contraseña <span class="text-red-500">*</span>
                      </label>
                      <input
                        id="adminPasswordConfirm"
                        type="password"
                        formControlName="adminPasswordConfirm"
                        placeholder="••••••••"
                        class="h-11 w-full rounded-lg border border-[#d6e4f5] bg-white px-4 text-xs sm:text-sm text-slate-800 placeholder:text-slate-400 focus:border-blue-600 focus:ring-4 focus:ring-blue-600/15 focus:outline-none transition"
                        [ngClass]="{
                          'border-red-400':
                            (empresaForm.errors?.['passwordMismatch'] ||
                              f['adminPasswordConfirm'].invalid) &&
                            f['adminPasswordConfirm'].touched,
                        }"
                      />
                      @if (
                        empresaForm.errors?.['passwordMismatch'] &&
                        f['adminPasswordConfirm'].touched
                      ) {
                        <span class="text-xs text-red-500 mt-1 block"
                          >Las contraseñas no coinciden.</span
                        >
                      }
                    </div>

                    <!-- Teléfono -->
                    <div class="sm:col-span-2">
                      <label
                        for="adminTelefono"
                        class="text-xs sm:text-sm font-medium text-slate-700 mb-1.5 block"
                      >
                        Teléfono de contacto (opcional)
                      </label>
                      <input
                        id="adminTelefono"
                        type="text"
                        formControlName="adminTelefono"
                        placeholder="+591 7XXXXXXX"
                        class="h-11 w-full rounded-lg border border-[#d6e4f5] bg-white px-4 text-xs sm:text-sm text-slate-800 placeholder:text-slate-400 focus:border-blue-600 focus:ring-4 focus:ring-blue-600/15 focus:outline-none transition"
                      />
                    </div>
                  </div>
                }

                <!-- =================================================== -->
                <!-- PASO 3: CONFIRMACIÓN Y ACTIVACIÓN                   -->
                <!-- =================================================== -->
                @if (paso() === 2) {
                  <div class="space-y-6 animate-in fade-in duration-200">
                    <!-- Resumen del Plan -->
                    @if (planSeleccionado(); as plan) {
                      <div
                        class="bg-gradient-to-br from-blue-50/90 via-sky-50/50 to-white border border-blue-200/80 rounded-xl p-5 shadow-[0_4px_16px_rgba(37,99,235,0.06)]"
                      >
                        <div
                          class="flex flex-col sm:flex-row sm:items-center justify-between gap-4"
                        >
                          <div>
                            <div class="flex items-center gap-2 mb-1.5 flex-wrap">
                              <span
                                class="text-xs font-semibold text-slate-500 uppercase tracking-wider"
                                >Plan seleccionado</span
                              >
                              @if (esPlanGratis()) {
                                <span
                                  class="inline-flex items-center gap-1.5 px-3 py-0.5 rounded-full text-xs font-bold bg-emerald-100 text-emerald-800 border border-emerald-200"
                                >
                                  <i class="pi pi-check text-[10px] text-emerald-600 font-bold"></i>
                                  Permanente &middot; &#36;0 / siempre
                                </span>
                              } @else {
                                <span
                                  class="inline-flex items-center gap-1.5 px-3 py-0.5 rounded-full text-xs font-bold bg-blue-100 text-blue-800 border border-blue-200"
                                >
                                  <i class="pi pi-bolt text-[10px] text-blue-600"></i>
                                  {{
                                    periodoSeleccionado() === 'ANUAL'
                                      ? 'Facturación Anual (-20%)'
                                      : 'Facturación Mensual'
                                  }}
                                </span>
                              }
                            </div>
                            <p class="font-extrabold text-slate-900 text-xl">{{ plan.nombre }}</p>
                            <p class="text-xs text-slate-600 mt-1">
                              Hasta {{ plan.maxUsuarios ?? '∞' }}
                              {{ plan.maxUsuarios === 1 ? 'usuario' : 'usuarios' }} &middot;
                              {{ plan.maxArticulos ?? '∞' }}
                              {{ plan.maxArticulos === 1 ? 'artículo' : 'artículos' }} &middot;
                              {{ plan.maxAlmacenes ?? '∞' }}
                              {{ plan.maxAlmacenes === 1 ? 'almacén' : 'almacenes' }}
                            </p>
                          </div>
                          <div
                            class="text-left sm:text-right shrink-0 bg-white/80 sm:bg-transparent p-3 sm:p-0 rounded-lg border sm:border-0 border-blue-100"
                          >
                            @if (esPlanGratis()) {
                              <div class="flex items-baseline sm:justify-end gap-1.5">
                                <span class="text-2xl sm:text-3xl font-black text-blue-600"
                                  >&#36;0</span
                                >
                                <span class="text-xs font-bold text-slate-500 uppercase"
                                  >/ siempre</span
                                >
                              </div>
                              <p class="text-xs font-semibold text-emerald-600 mt-1">
                                Sin costo ni fecha de vencimiento
                              </p>
                            } @else {
                              @if (periodoSeleccionado() === 'MENSUAL') {
                                <div class="flex items-baseline sm:justify-end gap-1.5">
                                  <span class="text-2xl sm:text-3xl font-black text-blue-600"
                                    >&#36;{{ plan.precioMensual | number: '1.0-0' }}</span
                                  >
                                  <span class="text-xs font-bold text-slate-500 uppercase"
                                    >/mes</span
                                  >
                                </div>
                                <p class="text-xs font-semibold text-slate-600 mt-1">
                                  Facturación mensual recurrente
                                </p>
                              } @else {
                                <div class="flex items-baseline sm:justify-end gap-1.5">
                                  <span class="text-2xl sm:text-3xl font-black text-blue-600"
                                    >&#36;{{
                                      (plan.precioAnual
                                        ? plan.precioAnual / 12
                                        : plan.precioMensual * 0.8
                                      ) | number: '1.2-2'
                                    }}</span
                                  >
                                  <span class="text-xs font-bold text-slate-500 uppercase"
                                    >/mes</span
                                  >
                                </div>
                                <p class="text-xs font-semibold text-blue-600 mt-1">
                                  &#36;{{ plan.precioAnual || 0 | number: '1.2-2' }} facturado al
                                  año (Ahorras 20%)
                                </p>
                              }
                            }
                          </div>
                        </div>
                      </div>
                    }

                    <!-- Resumen de Datos Ingresados -->
                    <div class="bg-slate-50 border border-slate-200/80 rounded-xl p-5">
                      <h4 class="text-xs font-bold text-slate-700 uppercase tracking-wider mb-3">
                        Resumen de cuenta
                      </h4>
                      <div class="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs sm:text-sm">
                        <div>
                          <span class="text-slate-400 block text-xs">Empresa:</span>
                          <span class="font-semibold text-slate-800">{{
                            f['razonSocial'].value
                          }}</span>
                        </div>
                        <div>
                          <span class="text-slate-400 block text-xs">RUC / NIT:</span>
                          <span class="font-semibold text-slate-800">{{ f['nit'].value }}</span>
                        </div>
                        <div>
                          <span class="text-slate-400 block text-xs">Sector / País:</span>
                          <span class="font-semibold text-slate-800"
                            >{{ f['tipoRubro'].value }} &middot; {{ f['pais'].value }}</span
                          >
                        </div>
                        <div>
                          <span class="text-slate-400 block text-xs">Administrador:</span>
                          <span class="font-semibold text-slate-800"
                            >{{ f['adminNombre'].value }} {{ f['adminApellido'].value }}</span
                          >
                        </div>
                        <div class="sm:col-span-2">
                          <span class="text-slate-400 block text-xs">Correo de acceso:</span>
                          <span class="font-semibold text-slate-800">{{
                            f['adminEmail'].value
                          }}</span>
                        </div>
                      </div>
                    </div>

                    <!-- Métodos de Activación según tipo de plan -->
                    @if (esPlanGratis()) {
                      <!-- Recuadro limpio e informativo para plan GRATIS -->
                      <div
                        class="bg-emerald-50/90 border border-emerald-200/90 rounded-xl p-5 flex items-start gap-3.5 text-emerald-950 shadow-xs"
                      >
                        <div
                          class="w-8 h-8 rounded-full bg-emerald-100 text-emerald-700 flex items-center justify-center shrink-0 mt-0.5"
                        >
                          <i class="pi pi-check text-base font-bold"></i>
                        </div>
                        <div class="space-y-1">
                          <h5 class="text-sm font-bold text-emerald-900">
                            &check; Plan Gratuito Permanente &mdash; &#36;0 hoy y sin fecha de
                            vencimiento. No se requiere tarjeta bancaria.
                          </h5>
                          <p class="text-xs text-emerald-800 leading-relaxed font-normal">
                            Tu empresa se creará de inmediato con acceso completo al cálculo MRP
                            básico, hasta 1 usuario y 50 artículos para siempre.
                          </p>
                        </div>
                      </div>
                    } @else {
                      <app-pago-saas
                        #pago
                        [plan]="planSeleccionado()"
                        [periodicidad]="periodoSeleccionado()"
                        [email]="f['adminEmail'].value"
                        [nit]="f['nit'].value"
                      />
                    }
                  </div>
                }
              </form>

              <!-- Caja Informativa de Aislamiento Multi-Tenant -->
              <div
                class="mt-6 bg-[#eef5ff] rounded-lg p-4 flex gap-3 items-start border border-blue-100/60"
              >
                <i class="pi pi-info-circle text-blue-600 text-lg shrink-0 mt-0.5"></i>
                <p class="text-[13px] text-blue-700 leading-relaxed font-normal">
                  Cada empresa se registra en un entorno aislado (multi-tenant), con su propia base
                  de datos y configuración.
                </p>
              </div>

              <!-- FILA DE ACCIONES INFERIOR -->
              <div class="mt-8 pt-4 flex items-center justify-between">
                <!-- Botón Izquierdo -->
                @if (paso() === 0) {
                  <a
                    routerLink="/"
                    class="inline-flex items-center gap-2 text-sm font-semibold text-blue-600 hover:text-blue-700 hover:underline no-underline"
                  >
                    <i class="pi pi-arrow-left text-xs"></i>
                    <span>Volver al inicio</span>
                  </a>
                } @else {
                  <button
                    type="button"
                    (click)="pasoAnterior()"
                    [disabled]="enviando()"
                    class="inline-flex items-center gap-2 text-sm font-semibold text-blue-600 hover:text-blue-700 hover:underline cursor-pointer bg-transparent border-none"
                  >
                    <i class="pi pi-arrow-left text-xs"></i>
                    <span>Atrás</span>
                  </button>
                }

                <!-- Botón Derecho (Siguiente o Registrar) -->
                @if (paso() === 0) {
                  <button
                    type="button"
                    (click)="siguientePaso1()"
                    class="h-12 px-8 rounded-lg bg-blue-600 hover:bg-blue-700 text-white font-semibold text-sm shadow-[0_8px_20px_rgba(37,99,235,0.28)] hover:-translate-y-0.5 active:scale-[0.98] transition-all cursor-pointer inline-flex items-center gap-2"
                  >
                    <span>Siguiente</span>
                    <i class="pi pi-arrow-right text-xs"></i>
                  </button>
                } @else if (paso() === 1) {
                  <button
                    type="button"
                    (click)="siguientePaso2()"
                    class="h-12 px-8 rounded-lg bg-blue-600 hover:bg-blue-700 text-white font-semibold text-sm shadow-[0_8px_20px_rgba(37,99,235,0.28)] hover:-translate-y-0.5 active:scale-[0.98] transition-all cursor-pointer inline-flex items-center gap-2"
                  >
                    <span>Siguiente</span>
                    <i class="pi pi-arrow-right text-xs"></i>
                  </button>
                } @else {
                  <button
                    type="button"
                    (click)="enviar()"
                    [disabled]="enviando()"
                    class="h-12 px-8 rounded-lg bg-blue-600 hover:bg-blue-700 text-white font-semibold text-sm shadow-[0_8px_20px_rgba(37,99,235,0.28)] hover:-translate-y-0.5 active:scale-[0.98] transition-all cursor-pointer inline-flex items-center gap-2 disabled:opacity-60"
                  >
                    @if (enviando()) {
                      <i class="pi pi-spin pi-spinner text-sm"></i>
                      <span>{{
                        esPlanGratis() ? 'Creando tu cuenta gratis...' : 'Activando suscripción...'
                      }}</span>
                    } @else {
                      @if (esPlanGratis()) {
                        <span>Crear mi cuenta gratis &rarr;</span>
                      } @else if (pago()?.metodo() === 'QR') {
                        <i class="pi pi-qrcode text-xs"></i>
                        <span>Confirmar pago QR y registrar empresa</span>
                      } @else {
                        <i class="pi pi-bolt text-xs"></i>
                        <span
                          >Iniciar suscripción {{ planSeleccionado()?.nombre || '' }} &rarr;</span
                        >
                      }
                    }
                  </button>
                }
              </div>
            </div>

            <!-- Enlace inferior "¿Ya tienes cuenta?" -->
            <p class="text-center text-slate-500 text-xs sm:text-sm mt-6">
              ¿Ya tienes cuenta?
              <a routerLink="/login" class="text-blue-600 font-semibold hover:underline ml-1">
                Inicia sesión
              </a>
            </p>
          </div>
        </div>
      </div>
    </div>
  `,
  styles: [
    `
      @keyframes pulseSubtle {
        0%,
        100% {
          transform: translateY(0);
        }
        50% {
          transform: translateY(-6px);
        }
      }
      .animate-pulse-subtle {
        animation: pulseSubtle 4s ease-in-out infinite;
      }
      @media (prefers-reduced-motion: reduce) {
        .animate-pulse-subtle {
          animation: none !important;
        }
      }
    `,
  ],
})
export class RegistroEmpresaPage implements OnInit {
  private readonly api = inject(SaasApiService);
  private readonly auth = inject(AuthService);
  private readonly messages = inject(MessageService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly fb = inject(FormBuilder);
  protected readonly pago = viewChild<PagoSaasComponent>('pago');

  readonly paso = signal(0);
  readonly enviando = signal(false);
  readonly errorMsg = signal<string | null>(null);
  readonly planes = signal<PlanSuscripcionResponse[]>([]);
  readonly planSeleccionado = signal<PlanSuscripcionResponse | null>(null);
  readonly periodoSeleccionado = signal<'MENSUAL' | 'ANUAL'>('MENSUAL');

  readonly esPlanGratis = computed(() => {
    const p = this.planSeleccionado();
    if (!p) return true;
    return p.nombre.toUpperCase() === 'GRATIS' || p.precioMensual === 0;
  });

  readonly empresaForm: FormGroup = this.fb.group(
    {
      // Paso 1: Datos de la empresa
      razonSocial: ['', [Validators.required, Validators.maxLength(150)]],
      nit: ['', Validators.required],
      tipoRubro: ['MANUFACTURA', Validators.required],
      pais: ['Bolivia', Validators.required],
      direccion: ['', Validators.required],
      ciudad: ['La Paz', Validators.required],
      zonaHoraria: ['(GMT-04:00) La Paz', Validators.required],

      // Paso 2: Datos del administrador
      adminNombre: ['', [Validators.required, Validators.maxLength(100)]],
      adminApellido: ['', [Validators.required, Validators.maxLength(100)]],
      adminEmail: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
      adminPassword: ['', [Validators.required, Validators.minLength(8)]],
      adminPasswordConfirm: ['', Validators.required],
      adminTelefono: [''],
    },
    { validators: passwordMatchValidator },
  );

  get f() {
    return this.empresaForm.controls;
  }
  ngOnInit(): void {
    this.api.getPlanes().subscribe({
      next: (data) => {
        this.planes.set(data);
        // Preseleccionar plan y periodicidad desde URL
        this.route.queryParamMap.subscribe((params) => {
          const planParam = params.get('planId') || params.get('plan');
          const periodoParam = params.get('periodo') || params.get('periodicidad');

          if (periodoParam && periodoParam.toUpperCase() === 'ANUAL') {
            this.periodoSeleccionado.set('ANUAL');
          } else {
            this.periodoSeleccionado.set('MENSUAL');
          }

          if (planParam) {
            const planParamLower = planParam.toLowerCase();
            const planEncontrado =
              data.find((p) => p.id === Number(planParam)) ??
              data.find((p) => p.nombre.toLowerCase() === planParamLower);
            if (planEncontrado) {
              this.planSeleccionado.set(planEncontrado);
              return;
            }
          }

          // Por defecto seleccionar el plan GRATIS
          const planGratis =
            data.find((p) => p.nombre.toUpperCase() === 'GRATIS' || p.precioMensual === 0) ??
            data[0];
          this.planSeleccionado.set(planGratis);
        });
      },
      error: (err) => {
        console.error('Error al cargar los planes:', err);
        this.errorMsg.set('No se pudieron cargar los planes. Verifica que el backend esté activo.');
      },
    });
  }

  siguientePaso1(): void {
    const fields = [
      'razonSocial',
      'nit',
      'tipoRubro',
      'pais',
      'direccion',
      'ciudad',
      'zonaHoraria',
    ];
    let valid = true;
    for (const fName of fields) {
      const c = this.empresaForm.get(fName);
      c?.markAsTouched();
      if (c?.invalid) valid = false;
    }
    if (valid) {
      this.paso.set(1);
      this.errorMsg.set(null);
    }
  }

  siguientePaso2(): void {
    const fields = [
      'adminNombre',
      'adminApellido',
      'adminEmail',
      'adminPassword',
      'adminPasswordConfirm',
    ];
    let valid = true;
    for (const fName of fields) {
      const c = this.empresaForm.get(fName);
      c?.markAsTouched();
      if (c?.invalid) valid = false;
    }
    if (this.empresaForm.errors?.['passwordMismatch']) {
      valid = false;
    }
    if (valid) {
      this.paso.set(2);
      this.errorMsg.set(null);
    }
  }

  pasoAnterior(): void {
    this.paso.update((p) => Math.max(0, p - 1));
    this.errorMsg.set(null);
  }

  async enviar(): Promise<void> {
    const plan = this.planSeleccionado();
    if (!plan || !Number.isFinite(Number(plan.id)) || this.empresaForm.invalid) {
      if (!plan) {
        this.errorMsg.set('No se pudo determinar el plan seleccionado. Recarga la página.');
      }
      return;
    }

    const gratis = this.esPlanGratis();
    this.enviando.set(true);
    this.errorMsg.set(null);

    const f = this.empresaForm.value as {
      razonSocial: string;
      nit: string;
      tipoRubro: string;
      adminNombre: string;
      adminApellido: string;
      adminEmail: string;
      adminPassword: string;
      adminTelefono: string;
    };

    let pagoDatos: Partial<RegistroEmpresaRequest>;
    if (gratis) {
      pagoDatos = {
        metodoPago: 'GRATIS_PERMANENTE',
        comprobantePago: 'GRATIS',
        referenciaPago: 'GRATIS',
      };
    } else {
      const componente = this.pago();
      if (!componente) {
        this.enviando.set(false);
        return;
      }
      try {
        const confirmado = await componente.confirmar();
        pagoDatos = {
          metodoPago: confirmado.metodoPago,
          paymentIntentId: confirmado.paymentIntentId,
          comprobantePago: confirmado.comprobantePago ?? '',
          referenciaPago: confirmado.comprobantePago,
        };
      } catch (error: unknown) {
        console.error('Error en el pago:', error);
        this.errorMsg.set(error instanceof Error ? error.message : 'No se pudo procesar el pago.');
        this.enviando.set(false);
        return;
      }
    }

    const requiereVerificacion =
      !gratis && (pagoDatos.metodoPago === 'QR' || pagoDatos.metodoPago === 'TRANSFERENCIA');

    this.api
      .registrarEmpresa({
        nit: f.nit,
        razonSocial: f.razonSocial,
        tipoRubro: f.tipoRubro || undefined,
        planId: Number(plan.id),
        metodoPago: '',
        comprobantePago: '',
        ...pagoDatos,
        periodicidad: gratis ? 'MENSUAL' : this.periodoSeleccionado(),
        adminNombre: f.adminNombre,
        adminApellido: f.adminApellido,
        adminEmail: f.adminEmail,
        adminPassword: f.adminPassword,
        adminTelefono: f.adminTelefono || undefined,
      })
      .subscribe({
        next: (loginRes) => {
          this.auth.setSession(loginRes);
          this.enviando.set(false);
          if (requiereVerificacion) {
            this.messages.add({
              severity: 'info',
              summary: 'Pago pendiente de verificación',
              detail:
                'Registramos tu empresa y tu comprobante. Podrás operar cuando un SUPER_ADMIN lo apruebe; sigue el estado en Mi suscripción.',
              life: 10000,
            });
            void this.router.navigate(['/administracion/suscripcion']);
            return;
          }
          void this.router.navigate(['/dashboard']);
        },
        error: (err) => {
          console.error('Error en registro:', err);
          this.enviando.set(false);
          const backendMsg = (err?.error?.detail ?? err?.error?.message) as string | undefined;
          const status = err?.status as number | undefined;
          if (backendMsg) {
            this.errorMsg.set(backendMsg);
          } else if (status === 409) {
            this.errorMsg.set('El NIT o el correo ya están registrados.');
          } else if (status === 0) {
            this.errorMsg.set('No se pudo conectar con el servidor. Verifica que el backend esté activo.');
          } else {
            this.errorMsg.set('Error inesperado al registrar la empresa. Intenta de nuevo.');
          }
        },
      });
  }
}