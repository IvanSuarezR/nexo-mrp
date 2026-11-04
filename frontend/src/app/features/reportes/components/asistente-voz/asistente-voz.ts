import { escuchar, Escucha, vozDisponible } from '@core/voz/dictado';
import { hablar } from '@core/voz/preferencia-voz';
import { legible } from '@shared/pipes/legible.pipe';
import { ChangeDetectionStrategy, Component, computed, inject, OnDestroy, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ToggleSwitchModule } from 'primeng/toggleswitch';
import { TooltipModule } from 'primeng/tooltip';
import { MessageService } from 'primeng/api';
import { AsistenteIaConsultaResponse, QbeConsultaRequest } from '../../models/reportes.models';
import { QbeEstado } from '../../services/qbe-estado';
import { ReportesService } from '../../services/reportes.service';

/** Pestaña 4: el agente responde preguntas de los reportes por voz o por texto. */
@Component({
  selector: 'app-asistente-voz',
  standalone: true,
  imports: [FormsModule, ToggleSwitchModule, TooltipModule],
  templateUrl: './asistente-voz.html',
  host: { class: 'block' },
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AsistenteVoz implements OnInit, OnDestroy {
  private readonly reportesService = inject(ReportesService);
  private readonly messageService = inject(MessageService);
  private readonly qbe = inject(QbeEstado);
  protected readonly vozDisponible = vozDisponible();

  /** Preguntas como las diría cualquiera en la planta. */
  protected readonly ejemplos = [
    '¿Qué me falta comprar esta semana?',
    '¿Qué pedidos están atrasados?',
    '¿Cuánto vale el inventario?',
    '¿Qué vamos a producir la próxima semana?',
    '¿Qué se está acabando en el almacén?',
  ];

  /** La consulta detrás de la respuesta, para verla completa y exportarla en Consultas. */
  protected readonly consultaDeLaRespuesta = computed<QbeConsultaRequest | null>(
    () => this.asistenteRespuesta()?.metadata?.['consulta'] ?? null,
  );
  private escucha: Escucha | null = null;

  /** Al abrir saluda con el resumen de la empresa; sin pregunta no se consulta al modelo de lenguaje. */
  ngOnInit(): void {
    this.asistenteLoading.set(true);
    this.reportesService.consultarAsistenteIa('').subscribe({
      next: (res) => {
        this.asistenteRespuesta.set(res);
        this.asistenteLoading.set(false);
      },
      error: () => this.asistenteLoading.set(false),
    });
  }

  protected abrirEnConsultas(consulta: QbeConsultaRequest): void {
    this.qbe.abrirConsulta(consulta, this.asistenteRespuesta()?.preguntaOriginal ?? '');
  }

  ngOnDestroy(): void {
    this.detenerEscuchaVoz();
    this.callarLectura();
  }

  iniciarEscuchaVoz(): void {
    this.escucha = escuchar(
      (texto) => {
        this.asistentePregunta.set(texto);
        this.consultarAsistente(texto);
      },
      (activa) => this.escuchandoVoz.set(activa),
    );
    if (!this.escucha) {
      this.messageService.add({
        severity: 'warn',
        summary: 'Micrófono no disponible',
        detail: 'Tu navegador no permite dictar por voz. Escribe la pregunta.',
      });
    }
  }

  detenerEscuchaVoz(): void {
    this.escucha?.detener();
    this.escuchandoVoz.set(false);
  }

  readonly asistenteLoading = signal(false);

  readonly asistentePregunta = signal('');

  readonly asistenteRespuesta = signal<AsistenteIaConsultaResponse | null>(null);

  readonly escuchandoVoz = signal(false);

  /** Preferencia de cada persona en este navegador; apagada por defecto. */
  private static readonly CLAVE_LECTURA = 'nexomrp.reportes.leerEnVozAlta';

  readonly lecturaEnVozAlta = signal(AsistenteVoz.lecturaGuardada());

  /** Activa o apaga la lectura en voz alta; al apagarla se calla lo que se esté leyendo. */
  cambiarLecturaEnVozAlta(activa: boolean): void {
    this.lecturaEnVozAlta.set(activa);
    try {
      localStorage.setItem(AsistenteVoz.CLAVE_LECTURA, String(activa));
    } catch {
      // Sin almacenamiento del navegador, la preferencia dura solo mientras la página esté abierta.
    }
    if (!activa) this.callarLectura();
  }

  private callarLectura(): void {
    if ('speechSynthesis' in window) window.speechSynthesis.cancel();
  }

  /** Respuesta del asistente: los códigos y los sí o no en palabras; el resto, tal cual. */
  legibleSiEsCodigo(valor: unknown): string {
    if (valor === null || valor === undefined || valor === '') return '-';
    if (typeof valor === 'boolean') return valor ? 'Sí' : 'No';
    return typeof valor === 'string' && /^[A-Z]+_[A-Z_]+$/.test(valor) ? legible(valor) : String(valor);
  }

  consultarAsistente(preguntaPrevia?: string): void {
    const pregunta = preguntaPrevia ?? this.asistentePregunta();
    if (!pregunta.trim()) return;

    this.asistenteLoading.set(true);
    this.reportesService.consultarAsistenteIa(pregunta).subscribe({
      next: (res) => {
        this.asistenteRespuesta.set(res);
        this.asistenteLoading.set(false);
        if (res.mensajeVoz && this.lecturaEnVozAlta()) {
          this.reproducirAudio(res.mensajeVoz);
        }
      },
      error: () => {
        this.asistenteLoading.set(false);
      },
    });
  }

  reproducirAudio(texto: string): void {
    try {
      hablar(texto);
    } catch {
      // Ignorar si el navegador bloquea la síntesis automática
    }
  }

  private static lecturaGuardada(): boolean {
    try {
      return localStorage.getItem(AsistenteVoz.CLAVE_LECTURA) === 'true';
    } catch {
      return false;
    }
  }

  getObjetoKeys(obj: any): string[] {
    return obj ? Object.keys(obj) : [];
  }

  /** QUIEBRES_STOCK → Quiebres stock. */
  etiquetaIntencion(intencion?: string): string {
    const conocidas: Record<string, string> = {
      CONSULTA: 'Consulta',
      QUIEBRES_STOCK: 'Quiebres de stock',
      VALOR_INVENTARIO: 'Valor del inventario',
      RESUMEN_GENERAL: 'Ayuda',
    };
    if (intencion && conocidas[intencion]) return conocidas[intencion];
    const texto = (intencion ?? '').replace(/_/g, ' ').toLowerCase();
    return texto.charAt(0).toUpperCase() + texto.slice(1);
  }

  /** Nombre de columna legible: cantidadFaltante → Cantidad faltante. El de una consulta ya viene listo. */
  etiquetaCampo(campo: string): string {
    if (/^[A-ZÁÉÍÓÚ]/.test(campo)) return campo;
    const conocidas: Record<string, string> = {
      accion: 'Acción',
      atpDisponible: 'ATP disponible',
      claseAbc: 'Clase ABC',
      codigo: 'Código',
      descripcion: 'Descripción',
      mpsFinal: 'MPS final',
      semanaQuiebre: 'Semana de quiebre',
    };
    if (conocidas[campo]) return conocidas[campo];
    const texto = campo.replace(/([a-z])([A-Z])/g, '$1 $2').toLowerCase();
    return texto.charAt(0).toUpperCase() + texto.slice(1);
  }

  /** El asistente marca énfasis con **negrita** y *cursiva*: se muestran sin los asteriscos. */
  readonly mensajeAsistenteHtml = computed(() => {
    const escapado = (this.asistenteRespuesta()?.mensajeTexto ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;');
    return escapado
      .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
      .replace(/\*(.+?)\*/g, '<em>$1</em>')
      .replace(/^- /gm, '• ');
  });
}
