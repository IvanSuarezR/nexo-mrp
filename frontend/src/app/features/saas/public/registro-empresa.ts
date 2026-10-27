import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import {
  FormBuilder,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CommonModule } from '@angular/common';
import { AuthService } from '../../../core/auth/auth.service';
import { LoginResponse } from '../../../core/auth/auth.models';
import { SaasApiService } from '../data/saas-api.service';
import { PlanSuscripcionResponse, RegistroEmpresaRequest } from '../data/saas.models';
import { PagoSaasComponent } from '../shared/pago-saas';

@Component({
  selector: 'app-registro-empresa',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink, PagoSaasComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="min-h-screen w-full flex items-center justify-center bg-gradient-to-b from-slate-50 via-blue-50/20 to-slate-100 text-slate-800 font-sans p-4 sm:p-6 lg:p-8">
      
      <!-- Contenedor Principal Amplio -->
      <div class="w-full max-w-3xl mx-auto flex flex-col items-center">

        <!-- Logo / Marca Header -->
        <div class="text-center mb-6">
          <div class="inline-flex items-center gap-2 mb-2">
            <span class="w-8 h-8 rounded-xl bg-blue-600 text-white font-black flex items-center justify-center text-sm shadow-md shadow-blue-500/30">N</span>
            <span class="font-black text-xl tracking-tight text-slate-900">Nexo<span class="text-blue-600">MRP</span></span>
          </div>
          <h1 class="text-2xl sm:text-3xl font-black text-slate-900 tracking-tight">
            Configura tu Espacio Industrial
          </h1>
          <p class="text-xs sm:text-sm text-slate-500 mt-1">
            En 3 pasos adaptaremos el motor MRP y el calendario a la realidad de tu fábrica.
          </p>
        </div>

        <!-- Indicador de Pasos (Stepper) -->
        <div class="w-full max-w-xl mb-8">
          <div class="flex items-center justify-between relative">
            <div class="absolute left-0 top-1/2 -translate-y-1/2 w-full h-1 bg-slate-200 z-0"></div>
            <div 
              class="absolute left-0 top-1/2 -translate-y-1/2 h-1 bg-blue-600 z-0 transition-all duration-300"
              [style.width]="pasoActual() === 1 ? '0%' : pasoActual() === 2 ? '50%' : '100%'"
            ></div>

            <!-- Paso 1 -->
            <button
              type="button"
              (click)="irAlPaso(1)"
              [disabled]="pasoActual() < 1"
              class="relative z-10 flex flex-col items-center gap-1.5 focus:outline-none cursor-pointer"
            >
              <div 
                class="w-10 h-10 rounded-full flex items-center justify-center text-xs font-black transition-all shadow-sm"
                [ngClass]="pasoActual() >= 1 ? 'bg-blue-600 text-white ring-4 ring-blue-100' : 'bg-white border-2 border-slate-300 text-slate-400'"
              >
                @if (pasoActual() > 1) {
                  <i class="pi pi-check text-xs"></i>
                } @else {
                  1
                }
              </div>
              <span class="text-[11px] font-bold" [ngClass]="pasoActual() >= 1 ? 'text-blue-700' : 'text-slate-400'">Empresa & Admin</span>
            </button>

            <!-- Paso 2 -->
            <button
              type="button"
              (click)="irAlPaso(2)"
              [disabled]="paso1Invalido() || pasoActual() < 2"
              class="relative z-10 flex flex-col items-center gap-1.5 focus:outline-none cursor-pointer disabled:cursor-not-allowed"
            >
              <div 
                class="w-10 h-10 rounded-full flex items-center justify-center text-xs font-black transition-all shadow-sm"
                [ngClass]="pasoActual() >= 2 ? 'bg-blue-600 text-white ring-4 ring-blue-100' : 'bg-white border-2 border-slate-300 text-slate-400'"
              >
                @if (pasoActual() > 2) {
                  <i class="pi pi-check text-xs"></i>
                } @else {
                  2
                }
              </div>
              <span class="text-[11px] font-bold" [ngClass]="pasoActual() >= 2 ? 'text-blue-700' : 'text-slate-400'">Perfil Fabril</span>
            </button>

            <!-- Paso 3 -->
            <button
              type="button"
              (click)="irAlPaso(3)"
              [disabled]="paso1Invalido() || paso2Invalido() || pasoActual() < 3"
              class="relative z-10 flex flex-col items-center gap-1.5 focus:outline-none cursor-pointer disabled:cursor-not-allowed"
            >
              <div 
                class="w-10 h-10 rounded-full flex items-center justify-center text-xs font-black transition-all shadow-sm"
                [ngClass]="pasoActual() === 3 ? 'bg-blue-600 text-white ring-4 ring-blue-100' : 'bg-white border-2 border-slate-300 text-slate-400'"
              >
                3
              </div>
              <span class="text-[11px] font-bold" [ngClass]="pasoActual() === 3 ? 'text-blue-700' : 'text-slate-400'">Plan & Pago</span>
            </button>
          </div>
        </div>

        <!-- Tarjeta del Formulario Principal -->
        <div class="w-full bg-white border border-slate-200/90 rounded-3xl p-6 sm:p-10 shadow-xl shadow-slate-200/60 transition-all">
          
          @if (errorMensaje()) {
            <div class="mb-6 p-4 rounded-2xl bg-rose-50 border border-rose-200 text-rose-700 text-xs font-medium flex items-center gap-3">
              <i class="pi pi-exclamation-circle text-rose-600 text-base shrink-0"></i>
              <span>{{ errorMensaje() }}</span>
            </div>
          }

          <form [formGroup]="form" (ngSubmit)="enviarRegistro()">

            <!-- ========================================== -->
            <!-- PASO 1: DATOS DE EMPRESA Y ADMINISTRADOR   -->
            <!-- ========================================== -->
            @if (pasoActual() === 1) {
              <div class="space-y-5 animate-fadeIn">
                <div>
                  <h2 class="text-lg font-black text-slate-900 tracking-tight">Datos Generales de la Empresa</h2>
                  <p class="text-xs text-slate-500">Ingresa la información jurídica de tu planta o taller.</p>
                </div>

                <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
                  <div>
                    <label class="block text-xs font-bold text-slate-700 mb-1">Razón Social / Nombre Comercial *</label>
                    <input
                      type="text"
                      formControlName="razonSocial"
                      placeholder="Ej. Industrias Mecánicas del Sur S.R.L."
                      class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-500/20 transition-all"
                    />
                    @if (f['razonSocial'].touched && f['razonSocial'].invalid) {
                      <span class="text-[10px] text-rose-600 font-semibold mt-1 block">La razón social es obligatoria (mín. 3 caracteres).</span>
                    }
                  </div>

                  <div>
                    <label class="block text-xs font-bold text-slate-700 mb-1">NIT / RUC / Identificación Fiscal *</label>
                    <input
                      type="text"
                      formControlName="nit"
                      placeholder="Ej. 1029384756"
                      class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-500/20 transition-all"
                    />
                    @if (f['nit'].touched && f['nit'].invalid) {
                      <span class="text-[10px] text-rose-600 font-semibold mt-1 block">El NIT es obligatorio.</span>
                    }
                  </div>
                </div>

                <div class="pt-3 border-t border-slate-100">
                  <h3 class="text-xs font-bold uppercase tracking-wider text-slate-400 mb-3">Usuario Administrador Principal</h3>
                  
                  <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    <div>
                      <label class="block text-xs font-bold text-slate-700 mb-1">Nombre *</label>
                      <input
                        type="text"
                        formControlName="adminNombre"
                        placeholder="Ej. Carlos"
                        class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-500/20 transition-all"
                      />
                    </div>
                    <div>
                      <label class="block text-xs font-bold text-slate-700 mb-1">Apellidos *</label>
                      <input
                        type="text"
                        formControlName="adminApellido"
                        placeholder="Ej. Méndez"
                        class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-500/20 transition-all"
                      />
                    </div>
                  </div>

                  <div class="grid grid-cols-1 sm:grid-cols-2 gap-4 mt-3">
                    <div>
                      <label class="block text-xs font-bold text-slate-700 mb-1">Correo Electrónico (Tu usuario de acceso) *</label>
                      <input
                        type="email"
                        formControlName="adminEmail"
                        placeholder="carlos@tuempresa.com"
                        class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-500/20 transition-all"
                      />
                    </div>
                    <div>
                      <label class="block text-xs font-bold text-slate-700 mb-1">Contraseña de Acceso *</label>
                      <input
                        type="password"
                        formControlName="adminPassword"
                        placeholder="Mínimo 8 caracteres"
                        class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-500/20 transition-all"
                      />
                    </div>
                  </div>
                </div>

                <div class="pt-4 flex justify-end">
                  <button
                    type="button"
                    (click)="avanzarPaso1()"
                    [disabled]="paso1Invalido()"
                    class="py-3 px-6 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs sm:text-sm shadow-lg shadow-blue-500/20 transition-all disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer flex items-center gap-2"
                  >
                    <span>Siguiente: Configurar Fábrica</span>
                    <i class="pi pi-arrow-right text-xs"></i>
                  </button>
                </div>
              </div>
            }

            <!-- ========================================== -->
            <!-- PASO 2: CUESTIONARIO ONBOARDING FABRIL     -->
            <!-- ========================================== -->
            @if (pasoActual() === 2) {
              <div class="space-y-6 animate-fadeIn">
                <div>
                  <h2 class="text-lg font-black text-slate-900 tracking-tight">Perfil Fabril & Operativo</h2>
                  <p class="text-xs text-slate-500">
                    Configuraremos automáticamente el calendario laboral y los parámetros del cálculo MRP.
                  </p>
                </div>

                <!-- Rubro / Sector -->
                <div>
                  <label class="block text-xs font-bold text-slate-700 mb-2">Rubro o Sector Industrial *</label>
                  <div class="grid grid-cols-2 sm:grid-cols-4 gap-2.5">
                    @for (r of rubros; track r.id) {
                      <button
                        type="button"
                        (click)="form.patchValue({ rubro: r.id })"
                        class="p-3 rounded-xl border text-left transition-all cursor-pointer flex flex-col gap-1 items-start"
                        [ngClass]="form.value.rubro === r.id ? 'border-blue-600 bg-blue-50/70 text-blue-900 font-bold ring-2 ring-blue-500/20' : 'border-slate-200 hover:border-slate-300 bg-white text-slate-700'"
                      >
                        <span class="text-base">{{ r.icon }}</span>
                        <span class="text-xs">{{ r.nombre }}</span>
                      </button>
                    }
                  </div>
                </div>

                <!-- Estrategia de Manufactura -->
                <div>
                  <label class="block text-xs font-bold text-slate-700 mb-2">Estrategia de Manufactura Principal *</label>
                  <div class="grid grid-cols-1 sm:grid-cols-3 gap-3">
                    <button
                      type="button"
                      (click)="form.patchValue({ tipoManufactura: 'MTS' })"
                      class="p-3.5 rounded-xl border text-left transition-all cursor-pointer"
                      [ngClass]="form.value.tipoManufactura === 'MTS' ? 'border-blue-600 bg-blue-50/70 text-blue-900 ring-2 ring-blue-500/20' : 'border-slate-200 hover:border-slate-300 bg-white text-slate-700'"
                    >
                      <div class="font-bold text-xs">Make-to-Stock (MTS)</div>
                      <div class="text-[11px] text-slate-500 mt-1">Producción continua contra inventario / stock proyectado.</div>
                    </button>
                    <button
                      type="button"
                      (click)="form.patchValue({ tipoManufactura: 'MTO' })"
                      class="p-3.5 rounded-xl border text-left transition-all cursor-pointer"
                      [ngClass]="form.value.tipoManufactura === 'MTO' ? 'border-blue-600 bg-blue-50/70 text-blue-900 ring-2 ring-blue-500/20' : 'border-slate-200 hover:border-slate-300 bg-white text-slate-700'"
                    >
                      <div class="font-bold text-xs">Make-to-Order (MTO)</div>
                      <div class="text-[11px] text-slate-500 mt-1">Producción a pedido específico de clientes con órdenes firmes.</div>
                    </button>
                    <button
                      type="button"
                      (click)="form.patchValue({ tipoManufactura: 'HIBRIDO' })"
                      class="p-3.5 rounded-xl border text-left transition-all cursor-pointer"
                      [ngClass]="form.value.tipoManufactura === 'HIBRIDO' ? 'border-blue-600 bg-blue-50/70 text-blue-900 ring-2 ring-blue-500/20' : 'border-slate-200 hover:border-slate-300 bg-white text-slate-700'"
                    >
                      <div class="font-bold text-xs">Híbrido</div>
                      <div class="text-[11px] text-slate-500 mt-1">Líneas combinadas de catálogo estándar y pedidos a medida.</div>
                    </button>
                  </div>
                </div>

                <!-- Capacidad Operativa y Turnos -->
                <div class="grid grid-cols-1 sm:grid-cols-2 gap-4 pt-2">
                  <div>
                    <label class="block text-xs font-bold text-slate-700 mb-1">Días Laborales por Semana *</label>
                    <select
                      formControlName="diasLaborales"
                      class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-500/20 transition-all cursor-pointer"
                    >
                      <option [value]="5">5 días (Lunes a Viernes)</option>
                      <option [value]="6">6 días (Lunes a Sábado - turno fin de semana)</option>
                    </select>
                    <span class="text-[11px] text-slate-400 mt-1 block">Afectará los días laborables del calendario industrial.</span>
                  </div>

                  <div>
                    <label class="block text-xs font-bold text-slate-700 mb-1">Turnos de Producción *</label>
                    <select
                      formControlName="turnosTrabajo"
                      class="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white text-xs text-slate-900 focus:outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-500/20 transition-all cursor-pointer"
                    >
                      <option [value]="1">1 Turno (8 horas/día)</option>
                      <option [value]="2">2 Turnos (16 horas/día)</option>
                      <option [value]="3">3 Turnos (24 horas continuo)</option>
                    </select>
                  </div>
                </div>

                <!-- Horizonte MRP -->
                <div>
                  <label class="block text-xs font-bold text-slate-700 mb-1">Horizonte de Planificación MRP Predeterminado *</label>
                  <div class="grid grid-cols-2 sm:grid-cols-4 gap-2.5">
                    @for (h of horizontes; track h.semanas) {
                      <button
                        type="button"
                        (click)="form.patchValue({ horizonteSemanas: h.semanas })"
                        class="p-2.5 rounded-xl border text-center transition-all cursor-pointer"
                        [ngClass]="form.value.horizonteSemanas === h.semanas ? 'border-blue-600 bg-blue-50/70 text-blue-900 font-bold ring-2 ring-blue-500/20' : 'border-slate-200 hover:border-slate-300 bg-white text-slate-700'"
                      >
                        <div class="text-xs">{{ h.label }}</div>
                        <div class="text-[10px] text-slate-400 mt-0.5">{{ h.desc }}</div>
                      </button>
                    }
                  </div>
                </div>

                <div class="pt-4 flex justify-between items-center border-t border-slate-100">
                  <button
                    type="button"
                    (click)="irAlPaso(1)"
                    class="py-2.5 px-4 rounded-xl text-slate-600 hover:bg-slate-100 font-bold text-xs transition-all cursor-pointer flex items-center gap-2"
                  >
                    <i class="pi pi-arrow-left text-xs"></i>
                    <span>Volver</span>
                  </button>
                  <button
                    type="button"
                    (click)="avanzarPaso2()"
                    [disabled]="paso2Invalido()"
                    class="py-3 px-6 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs sm:text-sm shadow-lg shadow-blue-500/20 transition-all disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer flex items-center gap-2"
                  >
                    <span>Siguiente: Seleccionar Plan y Pago</span>
                    <i class="pi pi-arrow-right text-xs"></i>
                  </button>
                </div>
              </div>
            }

            <!-- ========================================== -->
            <!-- PASO 3: PLAN & PAGO CON COMPONENTE REAL    -->
            <!-- ========================================== -->
            @if (pasoActual() === 3) {
              <div class="space-y-6 animate-fadeIn">
                <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
                  <div>
                    <h2 class="text-lg font-black text-slate-900 tracking-tight">Selección de Plan y Activación</h2>
                    <p class="text-xs text-slate-500">Elige la modalidad de suscripción para tu espacio de trabajo.</p>
                  </div>

                  <!-- Switch Mensual / Anual -->
                  <div class="inline-flex items-center p-1 rounded-xl bg-slate-100 border border-slate-200/80 self-start sm:self-auto">
                    <button
                      type="button"
                      (click)="setPeriodicidad('MENSUAL')"
                      class="px-3 py-1.5 rounded-lg text-xs font-bold transition-all cursor-pointer"
                      [ngClass]="periodicidad() === 'MENSUAL' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-500 hover:text-slate-900'"
                    >
                      Mensual
                    </button>
                    <button
                      type="button"
                      (click)="setPeriodicidad('ANUAL')"
                      class="px-3 py-1.5 rounded-lg text-xs font-bold transition-all cursor-pointer flex items-center gap-1.5"
                      [ngClass]="periodicidad() === 'ANUAL' ? 'bg-blue-600 text-white shadow-xs' : 'text-slate-500 hover:text-slate-900'"
                    >
                      <span>Anual</span>
                      <span class="text-[9px] px-1 py-0.2 rounded-full font-black uppercase" [ngClass]="periodicidad() === 'ANUAL' ? 'bg-white/20 text-white' : 'bg-emerald-100 text-emerald-800'">-20%</span>
                    </button>
                  </div>
                </div>

                <!-- Selector de Planes (4 tarjetas compactas) -->
                <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
                  @for (p of planes(); track p.id) {
                    <button
                      type="button"
                      (click)="seleccionarPlan(p)"
                      class="p-3.5 rounded-2xl border text-left transition-all cursor-pointer flex flex-col justify-between relative"
                      [ngClass]="planSeleccionado()?.id === p.id ? 'border-blue-600 bg-blue-50/40 shadow-md ring-2 ring-blue-500/20' : 'border-slate-200 bg-white hover:border-slate-300'"
                    >
                      @if (p.nombre.toUpperCase() === 'INTERMEDIO') {
                        <span class="absolute -top-2 right-3 px-2 py-0.5 rounded-full text-[9px] font-black bg-blue-600 text-white uppercase tracking-wider">Popular</span>
                      }
                      <div>
                        <div class="flex items-center justify-between mb-1">
                          <span class="text-xs font-black text-slate-800">{{ p.nombre }}</span>
                          @if (planSeleccionado()?.id === p.id) {
                            <i class="pi pi-check-circle text-blue-600 text-sm"></i>
                          }
                        </div>
                        <div class="text-base font-black text-slate-900">
                          @if (p.nombre.toUpperCase() === 'GRATIS') {
                            <span>$0</span>
                            <span class="text-[10px] font-normal text-emerald-600 ml-1">14 días trial</span>
                          } @else {
                            <span>\${{ periodicidad() === 'MENSUAL' ? p.precioMensual : (p.precioAnual || (p.precioMensual * 12 * 0.8 | number:'1.0-0')) }}</span>
                            <span class="text-[10px] font-normal text-slate-500">/{{ periodicidad() === 'MENSUAL' ? 'mes' : 'año' }}</span>
                          }
                        </div>
                        <div class="text-[10px] text-slate-500 mt-2 space-y-0.5">
                          <div>• {{ p.maxUsuarios ?? 'Ilimitados' }} usuario{{ p.maxUsuarios === 1 ? '' : 's' }}</div>
                          <div>• {{ p.maxArticulos ?? 'Ilimitados' }} artículos</div>
                          <div>• {{ p.maxAlmacenes ?? 'Ilimitados' }} almacenes</div>
                        </div>
                      </div>
                    </button>
                  }
                </div>

                <!-- Contenido de Pago según Plan -->
                @if (esPlanGratis()) {
                  <!-- Banner Plan Gratis 14 Días -->
                  <div class="p-5 rounded-2xl bg-emerald-50 border border-emerald-200/80 text-emerald-950 flex flex-col sm:flex-row items-center gap-4">
                    <div class="w-12 h-12 rounded-2xl bg-emerald-600 text-white flex items-center justify-center shrink-0 shadow-md shadow-emerald-500/20">
                      <i class="pi pi-sparkles text-xl"></i>
                    </div>
                    <div>
                      <h4 class="text-sm font-black text-emerald-950">Prueba Gratuita Completa por 14 Días Activada</h4>
                      <p class="text-xs text-emerald-800 mt-0.5 leading-relaxed">
                        No requieres tarjeta de crédito ni comprobante de depósito bancario. Tu espacio de trabajo se creará al instante con tus parámetros fabriles y acceso a evaluación.
                      </p>
                    </div>
                  </div>
                } @else if (planSeleccionado()) {
                  <!-- Integración de PagoSaasComponent (Stripe o QR) -->
                  <div class="border border-slate-200/80 rounded-2xl p-4 sm:p-6 bg-slate-50/50">
                    <app-pago-saas
                      #pagoComponent
                      [plan]="planSeleccionado()"
                      [periodicidad]="periodicidad()"
                      [email]="form.value.adminEmail"
                      [nit]="form.value.nit"
                    />
                  </div>
                }

                <!-- Botones Finales de Envío -->
                <div class="pt-4 flex justify-between items-center border-t border-slate-100">
                  <button
                    type="button"
                    (click)="irAlPaso(2)"
                    [disabled]="cargando()"
                    class="py-2.5 px-4 rounded-xl text-slate-600 hover:bg-slate-100 font-bold text-xs transition-all cursor-pointer flex items-center gap-2"
                  >
                    <i class="pi pi-arrow-left text-xs"></i>
                    <span>Volver al Perfil</span>
                  </button>

                  <button
                    type="submit"
                    [disabled]="form.invalid || !planSeleccionado() || cargando()"
                    class="py-3.5 px-8 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-black text-xs sm:text-sm shadow-xl shadow-blue-500/25 transition-all disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer flex items-center gap-2"
                  >
                    @if (cargando()) {
                      <i class="pi pi-spin pi-spinner text-xs"></i>
                      <span>Creando tu espacio fabril...</span>
                    } @else if (esPlanGratis()) {
                      <i class="pi pi-rocket text-xs"></i>
                      <span>Comenzar Prueba Gratis (14 Días)</span>
                    } @else {
                      <i class="pi pi-check text-xs"></i>
                      <span>Confirmar y Activar Cuenta</span>
                    }
                  </button>
                </div>
              </div>
            }

          </form>

          <div class="mt-8 pt-5 border-t border-slate-100 text-center text-xs text-slate-500">
            <span>¿Ya tienes una empresa registrada? </span>
            <a routerLink="/login" class="font-bold text-blue-600 hover:text-blue-700">
              Iniciar sesión →
            </a>
          </div>

        </div>

        <!-- Footer discreto inferior -->
        <div class="mt-6 text-center text-[11px] text-slate-400">
          &copy; 2026 NexoMRP &bull; Monolito Modular SaaS para Manufactura
        </div>

      </div>

    </div>
  `,
  styles: [`
    @keyframes fadeIn {
      from { opacity: 0; transform: translateY(6px); }
      to { opacity: 1; transform: translateY(0); }
    }
    .animate-fadeIn {
      animation: fadeIn 0.25s ease-out forwards;
    }
  `]
})
export class RegistroEmpresaPage implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(SaasApiService);
  private readonly auth = inject(AuthService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  readonly pagoComponent = viewChild<PagoSaasComponent>('pagoComponent');

  readonly pasoActual = signal<number>(1);
  readonly cargando = signal<boolean>(false);
  readonly errorMensaje = signal<string | null>(null);

  readonly planes = signal<PlanSuscripcionResponse[]>([]);
  readonly planSeleccionado = signal<PlanSuscripcionResponse | null>(null);
  readonly periodicidad = signal<'MENSUAL' | 'ANUAL'>('MENSUAL');

  readonly rubros = [
    { id: 'ALIMENTOS_BEBIDAS', nombre: 'Alimentos y Bebidas', icon: '🌾' },
    { id: 'METALMECANICA', nombre: 'Metalmecánica', icon: '⚙️' },
    { id: 'TEXTIL_CONFECCION', nombre: 'Textil y Confección', icon: '🧵' },
    { id: 'MADERA_MUEBLES', nombre: 'Madera y Muebles', icon: '🪵' },
    { id: 'PLASTICOS_QUIMICOS', nombre: 'Plásticos y Químicos', icon: '🧪' },
    { id: 'ELECTRONICA', nombre: 'Electrónica', icon: '⚡' },
    { id: 'OTRO', nombre: 'Otra Manufactura', icon: '🏭' },
  ];

  readonly horizontes = [
    { semanas: 4, label: '4 Semanas', desc: '1 Mes (Ciclos rápidos)' },
    { semanas: 8, label: '8 Semanas', desc: '2 Meses' },
    { semanas: 12, label: '12 Semanas', desc: '3 Meses (Recomendado)' },
    { semanas: 24, label: '24 Semanas', desc: '6 Meses (Largo plazo)' },
  ];

  readonly form: FormGroup = this.fb.group({
    // Paso 1: Empresa & Admin
    razonSocial: ['', [Validators.required, Validators.minLength(3)]],
    nit: ['', [Validators.required, Validators.minLength(3)]],
    adminNombre: ['', [Validators.required, Validators.minLength(2)]],
    adminApellido: ['', [Validators.required, Validators.minLength(2)]],
    adminEmail: ['', [Validators.required, Validators.email]],
    adminPassword: ['', [Validators.required, Validators.minLength(8)]],
    // Paso 2: Perfil Fabril
    rubro: ['METALMECANICA', [Validators.required]],
    tipoManufactura: ['MTS', [Validators.required]],
    diasLaborales: [5, [Validators.required]],
    turnosTrabajo: [1, [Validators.required]],
    horizonteSemanas: [12, [Validators.required]],
  });

  get f() {
    return this.form.controls;
  }

  ngOnInit(): void {
    this.cargarPlanes();
    this.leerQueryParams();
  }

  private cargarPlanes(): void {
    this.api.getPlanes().subscribe({
      next: (data) => {
        this.planes.set(data);
        // Si no hay plan seleccionado aún, autoseleccionar INTERMEDIO o el primero
        if (!this.planSeleccionado() && data.length > 0) {
          const pref = data.find((p) => p.nombre.toUpperCase() === 'INTERMEDIO') ?? data[0];
          this.planSeleccionado.set(pref);
        }
      },
      error: () => {
        // En caso de fallo de red, fallback seguro
        this.errorMensaje.set('No se pudieron consultar los planes vigentes. Recarga la página.');
      },
    });
  }

  private leerQueryParams(): void {
    this.route.queryParams.subscribe((params) => {
      if (params['email']) {
        this.form.patchValue({ adminEmail: params['email'] });
      }
      if (params['periodo'] === 'ANUAL' || params['periodo'] === 'MENSUAL') {
        this.periodicidad.set(params['periodo']);
      }
      const pId = Number(params['planId'] || params['plan']);
      if (pId) {
        const encontrado = this.planes().find((p) => p.id === pId);
        if (encontrado) {
          this.planSeleccionado.set(encontrado);
        }
      }
    });
  }

  irAlPaso(paso: number): void {
    if (paso === 2 && this.paso1Invalido()) return;
    if (paso === 3 && (this.paso1Invalido() || this.paso2Invalido())) return;
    this.errorMensaje.set(null);
    this.pasoActual.set(paso);
  }

  avanzarPaso1(): void {
    if (this.paso1Invalido()) {
      this.form.markAllAsTouched();
      return;
    }
    this.errorMensaje.set(null);
    this.pasoActual.set(2);
  }

  avanzarPaso2(): void {
    if (this.paso2Invalido()) {
      return;
    }
    this.errorMensaje.set(null);
    this.pasoActual.set(3);
  }

  paso1Invalido(): boolean {
    const { razonSocial, nit, adminNombre, adminApellido, adminEmail, adminPassword } = this.f;
    return Boolean(
      razonSocial.invalid ||
      nit.invalid ||
      adminNombre.invalid ||
      adminApellido.invalid ||
      adminEmail.invalid ||
      adminPassword.invalid
    );
  }

  paso2Invalido(): boolean {
    const { rubro, tipoManufactura, diasLaborales, turnosTrabajo, horizonteSemanas } = this.f;
    return Boolean(
      rubro.invalid ||
      tipoManufactura.invalid ||
      diasLaborales.invalid ||
      turnosTrabajo.invalid ||
      horizonteSemanas.invalid
    );
  }

  seleccionarPlan(p: PlanSuscripcionResponse): void {
    this.planSeleccionado.set(p);
  }

  setPeriodicidad(periodo: 'MENSUAL' | 'ANUAL'): void {
    this.periodicidad.set(periodo);
  }

  esPlanGratis(): boolean {
    return this.planSeleccionado()?.nombre.toUpperCase() === 'GRATIS';
  }

  async enviarRegistro(): Promise<void> {
    if (this.form.invalid || !this.planSeleccionado()) {
      this.form.markAllAsTouched();
      return;
    }

    this.cargando.set(true);
    this.errorMensaje.set(null);

    const val = this.form.value;
    const plan = this.planSeleccionado()!;
    const esGratis = this.esPlanGratis();

    let metodoPagoFinal = 'TRIAL_14_DIAS';
    let comprobantePagoFinal = 'NEXO_MRP_TRIAL_14_DIAS';
    let referenciaPagoFinal = 'NEXO_MRP_TRIAL_14_DIAS';
    let paymentIntentIdFinal: string | undefined;

    // Si es un plan de pago, invocar el componente de pago para confirmar Stripe o QR
    if (!esGratis) {
      const compPago = this.pagoComponent();
      if (!compPago) {
        this.cargando.set(false);
        this.errorMensaje.set('Componente de pago no disponible. Intenta nuevamente.');
        return;
      }
      try {
        const resultadoPago = await compPago.confirmar();
        metodoPagoFinal = resultadoPago.metodoPago;
        comprobantePagoFinal = resultadoPago.comprobantePago ?? 'PAGO_CONFIRMADO';
        referenciaPagoFinal = resultadoPago.paymentIntentId ?? resultadoPago.comprobantePago ?? 'PAGO_CONFIRMADO';
        paymentIntentIdFinal = resultadoPago.paymentIntentId;
      } catch (err: any) {
        this.cargando.set(false);
        this.errorMensaje.set(err?.message || 'Error al procesar el método de pago seleccionado.');
        return;
      }
    }

    const payload: RegistroEmpresaRequest = {
      razonSocial: val.razonSocial.trim(),
      nit: val.nit.trim(),
      adminNombre: val.adminNombre.trim(),
      adminApellido: val.adminApellido.trim(),
      adminEmail: val.adminEmail.trim().toLowerCase(),
      adminPassword: val.adminPassword,
      planId: plan.id,
      periodicidad: this.periodicidad(),
      metodoPago: metodoPagoFinal,
      comprobantePago: comprobantePagoFinal,
      referenciaPago: referenciaPagoFinal,
      paymentIntentId: paymentIntentIdFinal,
      // Cuestionario Onboarding fabril
      rubro: val.rubro,
      tipoManufactura: val.tipoManufactura,
      diasLaborales: Number(val.diasLaborales),
      turnosTrabajo: Number(val.turnosTrabajo),
      horizonteSemanas: Number(val.horizonteSemanas),
    };

    this.api.registrarEmpresa(payload).subscribe({
      next: (res: LoginResponse) => {
        this.cargando.set(false);
        if (res?.accessToken) {
          this.auth.setSession(res);
          void this.router.navigate(['/dashboard']);
        } else {
          void this.router.navigate(['/login'], { queryParams: { registrado: 'ok' } });
        }
      },
      error: (err: any) => {
        this.cargando.set(false);
        this.errorMensaje.set(
          err?.error?.message ||
          'Error al registrar la empresa. Verifica que el correo o razón social no estén ya registrados.'
        );
      },
    });
  }
}
