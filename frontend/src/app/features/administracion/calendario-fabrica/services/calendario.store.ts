import { computed, inject, Injectable, signal } from '@angular/core';
import {
  CalendarioResponse,
  DiaCalendarioCell,
  ResumenMes,
  VistaCalendario,
} from '../models/calendario-fabrica.model';
import {
  formatearFechaIso,
  MESES_ES_CAPITALIZADOS,
} from '../utils/date-utils';
import { CalendarioFabricaService } from './calendario-fabrica.service';
import { SessionResetService } from '@core/auth/session-reset.service';

@Injectable({ providedIn: 'root' })
export class CalendarioStore {
  private readonly calendarioService = inject(CalendarioFabricaService);
  private readonly sessionReset = inject(SessionResetService);

  constructor() {
    this.sessionReset.register(() => this.reset());
  }

  reset(): void {
    this.fechaVisible.set(new Date(new Date().getFullYear(), new Date().getMonth(), 1, 12, 0, 0));
    this.vistaActiva.set('mes');
    this.excepciones.set([]);
    this.proximasExcepciones.set([]);
    this.diasLaborables.set(null);
    this.loading.set(false);
    this.error.set(null);
  }

  // Estado con Signals
  readonly fechaVisible = signal<Date>(
    new Date(new Date().getFullYear(), new Date().getMonth(), 1, 12, 0, 0)
  );
  readonly vistaActiva = signal<VistaCalendario>('mes');
  readonly excepciones = signal<CalendarioResponse[]>([]);
  readonly proximasExcepciones = signal<CalendarioResponse[]>([]);
  readonly loading = signal<boolean>(false);
  readonly error = signal<string | null>(null);

  // Derivados de fecha
  readonly anio = computed(() => this.fechaVisible().getFullYear());
  readonly mes = computed(() => this.fechaVisible().getMonth() + 1);
  readonly nombreMesAnio = computed(() => {
    const nombre = MESES_ES_CAPITALIZADOS[this.mes() - 1] ?? '';
    return `${nombre} ${this.anio()}`;
  });

  // Rango de la grilla de mes (Lunes anterior al 1 hasta Domingo que cierre)
  readonly rangoMesVisible = computed(() => {
    const anio = this.anio();
    const mes = this.mes();

    const primerDia = new Date(anio, mes - 1, 1, 12, 0, 0);
    const ultimoDia = new Date(anio, mes, 0, 12, 0, 0);

    const diaSemanaPrimer = (primerDia.getDay() + 6) % 7; // 0=Lun, 6=Dom
    const fechaInicio = new Date(primerDia);
    fechaInicio.setDate(primerDia.getDate() - diaSemanaPrimer);

    const diaSemanaUltimo = (ultimoDia.getDay() + 6) % 7;
    const fechaFin = new Date(ultimoDia);
    fechaFin.setDate(ultimoDia.getDate() + (6 - diaSemanaUltimo));

    return {
      desdeIso: formatearFechaIso(fechaInicio),
      hastaIso: formatearFechaIso(fechaFin),
      fechaInicio,
      fechaFin,
    };
  });

  // Rango de la semana visible (Lunes a Domingo de fechaVisible)
  readonly rangoSemanaVisible = computed(() => {
    const ref = new Date(this.fechaVisible());
    ref.setHours(12, 0, 0, 0);
    const diaSemana = (ref.getDay() + 6) % 7; // 0=Lun
    const lunes = new Date(ref);
    lunes.setDate(ref.getDate() - diaSemana);
    const domingo = new Date(lunes);
    domingo.setDate(lunes.getDate() + 6);

    return {
      desdeIso: formatearFechaIso(lunes),
      hastaIso: formatearFechaIso(domingo),
      lunes,
      domingo,
    };
  });

  // Mapa de excepciones cargadas
  readonly mapaExcepciones = computed(() => {
    const mapa = new Map<string, CalendarioResponse>();
    for (const exc of this.excepciones()) {
      mapa.set(exc.fecha, exc);
    }
    return mapa;
  });

  // Días por semana que eligió la empresa al registrarse; null si no los indicó.
  private readonly diasLaborables = signal<number | null>(null);

  // Fines de semana que la empresa trabaja siempre: no son días especiales. Sin dato del registro se
  // deducen de las filas cargadas.
  private readonly finesDeSemanaLaborables = computed(() => {
    const dias = this.diasLaborables();
    if (dias !== null) {
      return new Set(dias >= 7 ? [0, 6] : dias === 6 ? [6] : []);
    }
    const laborables = new Map<number, number>();
    const descansos = new Map<number, number>();
    const fechas = new Set<string>();
    for (const reg of [...this.excepciones(), ...this.proximasExcepciones()]) {
      if (fechas.has(reg.fecha)) continue;
      fechas.add(reg.fecha);
      const dia = new Date(`${reg.fecha}T12:00:00`).getDay();
      if (dia !== 0 && dia !== 6) continue;
      const cuenta = reg.esLaborable ? laborables : descansos;
      cuenta.set(dia, (cuenta.get(dia) ?? 0) + 1);
    }
    return new Set([...laborables]
      .filter(([dia, veces]) => veces >= 3 && veces > (descansos.get(dia) ?? 0))
      .map(([dia]) => dia));
  });

  /** El calendario guarda todos los días del año: solo es especial lo que se aparta de la semana normal. */
  esDiaEspecial(reg: CalendarioResponse): boolean {
    const dia = new Date(`${reg.fecha}T12:00:00`).getDay();
    const esFinDeSemana = dia === 0 || dia === 6;
    if (!reg.esLaborable) {
      return !esFinDeSemana || !!(reg.motivoNoLaborable && reg.motivoNoLaborable !== 'Fin de semana');
    }
    return esFinDeSemana && !this.finesDeSemanaLaborables().has(dia);
  }

  // Celdas para la vista MES
  readonly diasMesGrid = computed<DiaCalendarioCell[]>(() => {
    const { fechaInicio, fechaFin } = this.rangoMesVisible();
    const anio = this.anio();
    const mes = this.mes();
    const hoyIso = formatearFechaIso(new Date());
    const mapa = this.mapaExcepciones();

    const celdas: DiaCalendarioCell[] = [];
    const actual = new Date(fechaInicio);

    while (actual <= fechaFin) {
      const iso = formatearFechaIso(actual);
      const reg = mapa.get(iso);
      const dayOfWeek = actual.getDay();
      const esFinDeSemana = (dayOfWeek === 0 || dayOfWeek === 6) && !this.finesDeSemanaLaborables().has(dayOfWeek);
      const tieneExcepcion = !!reg && this.esDiaEspecial(reg);
      const esLaborable = reg ? reg.esLaborable : !esFinDeSemana;
      const esDelMes = actual.getFullYear() === anio && actual.getMonth() + 1 === mes;
      const esHoy = iso === hoyIso;

      celdas.push({
        fechaIso: iso,
        fecha: new Date(actual),
        numeroDia: actual.getDate(),
        esDelMes,
        esHoy,
        esFinDeSemana,
        esLaborable,
        tieneExcepcion,
        registro: reg,
        motivo: reg?.motivoNoLaborable ?? null,
      });

      actual.setDate(actual.getDate() + 1);
    }

    return celdas;
  });

  // Celdas para la vista SEMANA (7 días)
  readonly diasSemanaGrid = computed<DiaCalendarioCell[]>(() => {
    const { lunes, domingo } = this.rangoSemanaVisible();
    const anio = this.anio();
    const mes = this.mes();
    const hoyIso = formatearFechaIso(new Date());
    const mapa = this.mapaExcepciones();

    const celdas: DiaCalendarioCell[] = [];
    const actual = new Date(lunes);

    while (actual <= domingo) {
      const iso = formatearFechaIso(actual);
      const reg = mapa.get(iso);
      const dayOfWeek = actual.getDay();
      const esFinDeSemana = (dayOfWeek === 0 || dayOfWeek === 6) && !this.finesDeSemanaLaborables().has(dayOfWeek);
      const tieneExcepcion = !!reg && this.esDiaEspecial(reg);
      const esLaborable = reg ? reg.esLaborable : !esFinDeSemana;
      const esDelMes = actual.getFullYear() === anio && actual.getMonth() + 1 === mes;
      const esHoy = iso === hoyIso;

      celdas.push({
        fechaIso: iso,
        fecha: new Date(actual),
        numeroDia: actual.getDate(),
        esDelMes,
        esHoy,
        esFinDeSemana,
        esLaborable,
        tieneExcepcion,
        registro: reg,
        motivo: reg?.motivoNoLaborable ?? null,
      });

      actual.setDate(actual.getDate() + 1);
    }

    return celdas;
  });

  // Excepciones del mes visible para la vista LISTA
  readonly excepcionesMesLista = computed<CalendarioResponse[]>(() => {
    const anio = this.anio();
    const mes = this.mes();
    const prefix = `${anio}-${String(mes).padStart(2, '0')}`;

    return this.excepciones()
      .filter((exc) => exc.fecha.startsWith(prefix) && this.esDiaEspecial(exc))
      .sort((a, b) => a.fecha.localeCompare(b.fecha));
  });

  // Resumen del Mes (Días laborales, No laborables, Fines de semana)
  readonly resumenMes = computed<ResumenMes>(() => {
    const anio = this.anio();
    const mes = this.mes();
    const mapa = this.mapaExcepciones();

    const ultimoDiaNum = new Date(anio, mes, 0).getDate();
    let diasLaborales = 0;
    let diasNoLaborables = 0;
    let finesDeSemana = 0;

    for (let dia = 1; dia <= ultimoDiaNum; dia++) {
      const d = new Date(anio, mes - 1, dia, 12, 0, 0);
      const iso = formatearFechaIso(d);
      const dayOfWeek = d.getDay();
      const esFin = dayOfWeek === 0 || dayOfWeek === 6;
      const reg = mapa.get(iso);

      if (esFin) {
        if (reg?.esLaborable === true) {
          diasLaborales++;
        } else {
          finesDeSemana++;
        }
      } else {
        if (reg && reg.esLaborable === false) {
          diasNoLaborables++;
        } else {
          diasLaborales++;
        }
      }
    }

    return { diasLaborales, diasNoLaborables, finesDeSemana };
  });

  // Próximas 5 excepciones desde hoy
  readonly proximasCinco = computed<CalendarioResponse[]>(() => {
    const hoyIso = formatearFechaIso(new Date());
    return this.proximasExcepciones()
      .filter((exc) => exc.fecha >= hoyIso && this.esDiaEspecial(exc))
      .sort((a, b) => a.fecha.localeCompare(b.fecha))
      .slice(0, 5);
  });

  // Navegación
  irHoy(): void {
    const hoy = new Date();
    this.fechaVisible.set(new Date(hoy.getFullYear(), hoy.getMonth(), hoy.getDate(), 12, 0, 0));
    this.cargarDatos();
  }

  mesAnterior(): void {
    const f = new Date(this.fechaVisible());
    f.setMonth(f.getMonth() - 1);
    this.fechaVisible.set(f);
    this.cargarDatos();
  }

  mesSiguiente(): void {
    const f = new Date(this.fechaVisible());
    f.setMonth(f.getMonth() + 1);
    this.fechaVisible.set(f);
    this.cargarDatos();
  }

  anioAnterior(): void {
    const f = new Date(this.fechaVisible());
    f.setFullYear(f.getFullYear() - 1);
    this.fechaVisible.set(f);
    this.cargarDatos();
  }

  anioSiguiente(): void {
    const f = new Date(this.fechaVisible());
    f.setFullYear(f.getFullYear() + 1);
    this.fechaVisible.set(f);
    this.cargarDatos();
  }

  semanaAnterior(): void {
    const f = new Date(this.fechaVisible());
    f.setDate(f.getDate() - 7);
    this.fechaVisible.set(f);
    this.cargarDatos();
  }

  semanaSiguiente(): void {
    const f = new Date(this.fechaVisible());
    f.setDate(f.getDate() + 7);
    this.fechaVisible.set(f);
    this.cargarDatos();
  }

  setVista(vista: VistaCalendario): void {
    this.vistaActiva.set(vista);
    this.cargarDatos();
  }

  setFechaSeleccionada(fecha: Date): void {
    this.fechaVisible.set(new Date(fecha.getFullYear(), fecha.getMonth(), fecha.getDate(), 12, 0, 0));
    this.cargarDatos();
  }

  // Carga de datos desde Backend
  cargarDatos(): void {
    const vista = this.vistaActiva();
    let desde: string;
    let hasta: string;

    if (vista === 'semana') {
      const rango = this.rangoSemanaVisible();
      desde = rango.desdeIso;
      hasta = rango.hastaIso;
    } else {
      const rango = this.rangoMesVisible();
      desde = rango.desdeIso;
      hasta = rango.hastaIso;
    }

    this.loading.set(true);
    this.error.set(null);

    if (this.diasLaborables() === null) {
      this.calendarioService.getSemanaLaboral().subscribe({
        next: ({ diasLaborables }) => this.diasLaborables.set(diasLaborables),
        error: () => this.diasLaborables.set(null),
      });
    }

    this.calendarioService.getCalendario(desde, hasta).subscribe({
      next: (data) => {
        this.excepciones.set(data ?? []);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set('No se pudo cargar el calendario de fábrica.');
        this.loading.set(false);
      },
    });

    this.cargarProximos();
  }

  cargarProximos(): void {
    const hoy = new Date();
    const hoyIso = formatearFechaIso(hoy);
    const mas90 = new Date(hoy);
    mas90.setDate(hoy.getDate() + 90);
    const mas90Iso = formatearFechaIso(mas90);

    this.calendarioService.getCalendario(hoyIso, mas90Iso).subscribe({
      next: (data) => {
        this.proximasExcepciones.set(data ?? []);
      },
      error: () => {
        // Silencioso para proximos
      },
    });
  }

  // Mutaciones locales reactivas sin recargar toda la pantalla
  agregarExcepcionLocal(ex: CalendarioResponse): void {
    this.excepciones.update((list) => [...list.filter((item) => item.id !== ex.id), ex]);
    this.proximasExcepciones.update((list) => [...list.filter((item) => item.id !== ex.id), ex]);
  }

  actualizarExcepcionLocal(ex: CalendarioResponse): void {
    this.excepciones.update((list) => list.map((item) => (item.id === ex.id ? ex : item)));
    this.proximasExcepciones.update((list) => list.map((item) => (item.id === ex.id ? ex : item)));
  }

  eliminarExcepcionLocal(id: number): void {
    this.excepciones.update((list) => list.filter((item) => item.id !== id));
    this.proximasExcepciones.update((list) => list.filter((item) => item.id !== id));
  }
}
