import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  computed,
  effect,
  inject,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { TooltipModule } from 'primeng/tooltip';
import {
  AsistenteAyudaService,
  CatalogoAyuda,
  MensajeAyuda,
  TemaAyuda,
  formatearRespuesta,
  textoBloqueo,
} from '@core/ayuda/asistente-ayuda.service';

/**
 * Asistente del manual de usuario: responde "¿cómo hago…?" con los pasos del manual, solo sobre lo
 * que el rol y el plan de la persona permiten, y la lleva a la pantalla. Panel lateral en escritorio y
 * hoja a pantalla casi completa en el celular.
 */
@Component({
  selector: 'app-asistente-ayuda',
  standalone: true,
  imports: [RouterLink, TooltipModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '(document:keydown.escape)': 'cerrar()' },
  template: `
    @if (servicio.abierto()) {
      <section
        role="dialog"
        aria-modal="false"
        aria-labelledby="asistente-titulo"
        class="fixed inset-x-0 bottom-0 z-50 flex h-[88dvh] flex-col overflow-hidden rounded-t-2xl border border-line bg-card shadow-2xl sm:inset-x-auto sm:bottom-4 sm:right-4 sm:top-[68px] sm:h-auto sm:w-[400px] sm:rounded-2xl"
      >
        <header class="flex items-center gap-3 border-b border-line px-4 py-3">
          <span
            class="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-brand-soft text-brand"
          >
            <i class="pi pi-sparkles" aria-hidden="true"></i>
          </span>
          <div class="min-w-0 flex-1">
            <h2 id="asistente-titulo" class="truncate text-sm font-bold text-ink">
              Asistente de NexoMRP
            </h2>
            <p class="truncate text-meta text-muted">
              {{ catalogo()?.conIa ? 'Con IA · ' : '' }}Pasos del manual según tu rol y tu plan
            </p>
          </div>
          <button
            type="button"
            (click)="verTemas.set(!verTemas())"
            [attr.aria-pressed]="verTemas()"
            class="flex size-9 items-center justify-center rounded-lg text-muted hover:bg-subtle hover:text-ink"
            aria-label="Todos los temas"
            pTooltip="Todos los temas"
            tooltipPosition="bottom"
          >
            <i class="pi pi-list" aria-hidden="true"></i>
          </button>
          <button
            type="button"
            (click)="reiniciar()"
            class="flex size-9 items-center justify-center rounded-lg text-muted hover:bg-subtle hover:text-ink"
            aria-label="Nueva conversación"
            pTooltip="Nueva conversación"
            tooltipPosition="bottom"
          >
            <i class="pi pi-refresh" aria-hidden="true"></i>
          </button>
          <button
            type="button"
            (click)="cerrar()"
            class="flex size-9 items-center justify-center rounded-lg text-muted hover:bg-subtle hover:text-ink"
            aria-label="Cerrar el asistente"
          >
            <i class="pi pi-times" aria-hidden="true"></i>
          </button>
        </header>

        @if (verTemas()) {
          <div class="flex-1 overflow-y-auto px-3 py-3">
            <p class="px-1 pb-2 text-meta text-muted">
              Lo que puedo explicarte con tu rol y tu plan:
            </p>
            <ul class="space-y-1">
              @for (tema of catalogo()?.temas ?? []; track tema.id) {
                <li>
                  <button
                    type="button"
                    (click)="preguntarTema(tema)"
                    class="flex w-full items-center gap-2 rounded-lg px-2 py-2 text-left text-sm text-ink hover:bg-subtle"
                  >
                    <i class="pi pi-angle-right text-meta text-muted" aria-hidden="true"></i>
                    <span class="min-w-0 flex-1">{{ tema.titulo }}</span>
                  </button>
                </li>
              } @empty {
                <li class="px-2 py-6 text-center text-sm text-muted">Cargando temas…</li>
              }
            </ul>
          </div>
        } @else {
          <div #hilo class="flex-1 space-y-3 overflow-y-auto px-4 py-4" aria-live="polite">
            <div class="max-w-[90%] rounded-2xl rounded-tl-sm bg-subtle px-3 py-2 text-sm text-ink">
              Hola. Pregúntame cómo hacer algo en NexoMRP y te doy los pasos. Solo te hablo de lo
              que tu rol y el plan de tu empresa permiten.
            </div>
            @if (servicio.mensajes().length === 0) {
              <div class="flex flex-wrap gap-2">
                @for (sugerencia of catalogo()?.sugerencias ?? []; track sugerencia) {
                  <button
                    type="button"
                    (click)="enviar(sugerencia)"
                    class="min-h-9 rounded-full border border-line bg-card px-3 py-2 text-left text-meta font-medium text-ink hover:border-brand hover:text-brand"
                  >
                    {{ sugerencia }}
                  </button>
                }
              </div>
            }

            @for (mensaje of servicio.mensajes(); track $index; let ultimo = $last) {
              @if (mensaje.autor === 'persona') {
                <div
                  class="ml-auto max-w-[85%] rounded-2xl rounded-tr-sm bg-brand px-3 py-2 text-sm text-[var(--tenant-primary-contrast)]"
                >
                  {{ mensaje.texto }}
                </div>
              } @else {
                <div class="max-w-[92%] space-y-2">
                  <div
                    class="rounded-2xl rounded-tl-sm px-3 py-2 text-sm leading-relaxed"
                    [class]="
                      mensaje.error
                        ? 'border border-danger/30 bg-card text-danger'
                        : 'bg-subtle text-ink'
                    "
                    [innerHTML]="formatear(mensaje.texto)"
                  ></div>
                  @if (mensaje.bloqueo; as bloqueo) {
                    <p class="flex items-center gap-1.5 px-1 text-meta text-muted">
                      <i class="pi pi-lock text-[10px]" aria-hidden="true"></i
                      >{{ textoBloqueo(bloqueo) }}
                    </p>
                  }
                  @for (tema of mensaje.temas ?? []; track tema.id; let primero = $first) {
                    @if (primero && tema.ruta && tema.ruta !== rutaActual()) {
                      <a
                        [routerLink]="tema.ruta"
                        (click)="alNavegar()"
                        class="inline-flex h-9 items-center gap-1.5 rounded-lg border border-line bg-card px-3 text-meta font-semibold text-brand hover:bg-brand-soft"
                      >
                        <i class="pi pi-arrow-right text-[10px]" aria-hidden="true"></i>Ir a la
                        pantalla
                      </a>
                    }
                  }
                  @if (ultimo && (mensaje.sugerencias ?? []).length > 0) {
                    <div class="flex flex-wrap gap-2 pt-1">
                      @for (sugerencia of mensaje.sugerencias; track sugerencia) {
                        <button
                          type="button"
                          (click)="enviar(sugerencia)"
                          class="min-h-9 rounded-full border border-line bg-card px-3 py-2 text-left text-meta font-medium text-ink hover:border-brand hover:text-brand"
                        >
                          {{ sugerencia }}
                        </button>
                      }
                    </div>
                  }
                </div>
              }
            }
            @if (servicio.pensando()) {
              <div
                class="inline-flex items-center gap-2 rounded-2xl bg-subtle px-3 py-2 text-meta text-muted"
                role="status"
              >
                <i class="pi pi-spin pi-spinner text-meta" aria-hidden="true"></i>Buscando en el
                manual…
              </div>
            }
          </div>
        }

        <form (submit)="enviarDesdeCampo($event)" class="border-t border-line p-3">
          <label for="asistente-pregunta" class="mb-1 block text-meta font-semibold text-ink"
            >Tu pregunta</label
          >
          <div class="flex items-end gap-2">
            <textarea
              #campo
              id="asistente-pregunta"
              rows="1"
              maxlength="500"
              [value]="borrador()"
              (input)="borrador.set($any($event.target).value); faltaPregunta.set(false)"
              [attr.aria-invalid]="faltaPregunta() || null"
              [attr.aria-describedby]="faltaPregunta() ? 'asistente-pregunta-error' : null"
              (keydown.enter)="alPresionarEnter($event)"
              [placeholder]="ejemplo()"
              class="max-h-28 min-h-11 flex-1 resize-none rounded-xl border border-line bg-card px-3 py-2.5 text-sm text-ink outline-none placeholder:text-muted focus:border-brand"
            ></textarea>
            <button
              type="submit"
              [disabled]="servicio.pensando()"
              class="flex size-11 shrink-0 items-center justify-center rounded-xl bg-brand text-[var(--tenant-primary-contrast)] hover:bg-brand-strong disabled:opacity-40"
              aria-label="Enviar pregunta"
              pTooltip="Enviar pregunta"
              tooltipPosition="top"
            >
              <i class="pi pi-send" aria-hidden="true"></i>
            </button>
          </div>
          @if (faltaPregunta()) {
            <p id="asistente-pregunta-error" class="mt-1.5 text-meta text-danger">
              Escribe tu pregunta o toca una de las sugeridas.
            </p>
          }
        </form>
      </section>
    }
  `,
})
export class AsistenteAyuda {
  protected readonly servicio = inject(AsistenteAyudaService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  private readonly campo = viewChild<ElementRef<HTMLTextAreaElement>>('campo');
  private readonly hilo = viewChild<ElementRef<HTMLElement>>('hilo');
  /** Elemento que tenía el foco al abrir (el botón Ayuda de la barra): lo recupera al cerrar. */
  private focoPrevio: HTMLElement | null = null;

  protected readonly catalogo = signal<CatalogoAyuda | null>(null);
  protected readonly verTemas = signal(false);
  protected readonly borrador = signal('');
  protected readonly faltaPregunta = signal(false);
  protected readonly rutaActual = signal(this.router.url.split(/[?#]/)[0]);
  private rutaDelCatalogo: string | null = null;
  protected readonly formatear = formatearRespuesta;
  protected readonly textoBloqueo = textoBloqueo;
  protected readonly cantidad = computed(() => this.servicio.mensajes().length);
  /** Ejemplo del campo: una pregunta que la persona sí puede hacer (no una tarea ajena a su rol). */
  protected readonly ejemplo = computed(
    () => this.catalogo()?.sugerencias[0] ?? 'Escribe tu pregunta',
  );

  constructor() {
    // Al abrirse (desde la barra superior) carga los temas de la pantalla actual y enfoca el campo.
    effect(() => {
      if (this.servicio.abierto()) {
        untracked(() => this.alAbrir());
      }
    });
    // Baja al último mensaje cuando llega uno nuevo.
    effect(() => {
      this.cantidad();
      this.servicio.pensando();
      untracked(() =>
        queueMicrotask(() => {
          const hilo = this.hilo()?.nativeElement;
          hilo?.scrollTo({ top: hilo.scrollHeight });
        }),
      );
    });
  }

  private alAbrir(): void {
    this.focoPrevio = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    this.rutaActual.set(this.router.url.split(/[?#]/)[0]);
    this.cargarCatalogo();
    setTimeout(() => this.campo()?.nativeElement.focus());
  }

  protected cerrar(): void {
    if (!this.servicio.abierto()) return;
    this.servicio.abierto.set(false);
    this.verTemas.set(false);
    this.focoPrevio?.focus();
  }

  protected reiniciar(): void {
    this.servicio.mensajes.set([]);
    this.verTemas.set(false);
    this.campo()?.nativeElement.focus();
  }

  /** En el celular el panel tapa la pantalla: al ir a otra pantalla se cierra. */
  protected alNavegar(): void {
    if (typeof window !== 'undefined' && window.innerWidth < 640) {
      this.cerrar();
    }
    this.rutaActual.set(this.router.url.split(/[?#]/)[0]);
  }

  protected preguntarTema(tema: TemaAyuda): void {
    this.verTemas.set(false);
    this.enviar(tema.titulo);
  }

  protected alPresionarEnter(evento: Event): void {
    const teclado = evento as KeyboardEvent;
    if (!teclado.shiftKey) {
      teclado.preventDefault();
      this.enviar(this.borrador());
    }
  }

  protected enviarDesdeCampo(evento: Event): void {
    evento.preventDefault();
    this.enviar(this.borrador());
  }

  protected enviar(texto: string): void {
    const pregunta = texto.trim();
    if (this.servicio.pensando()) return;
    if (!pregunta) {
      this.faltaPregunta.set(true);
      this.campo()?.nativeElement.focus();
      return;
    }
    this.borrador.set('');
    // También el campo: al pegar y enviar enseguida, Angular pudo no alcanzar a dibujar lo escrito y
    // el enlace [value] no notaría el cambio.
    const campo = this.campo()?.nativeElement;
    if (campo) campo.value = '';
    this.servicio.mensajes.update((m) => [...m, { autor: 'persona', texto: pregunta }]);
    this.servicio.pensando.set(true);
    this.servicio
      .preguntar(pregunta)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (respuesta) => {
          const mensaje: MensajeAyuda = {
            autor: 'asistente',
            texto: respuesta.respuesta,
            temas: respuesta.temas,
            sugerencias: respuesta.sugerencias,
            motor: respuesta.motor,
            bloqueo: respuesta.bloqueado?.motivo,
          };
          this.servicio.mensajes.update((m) => [...m, mensaje]);
          this.servicio.pensando.set(false);
        },
        error: () => {
          this.servicio.mensajes.update((m) => [
            ...m,
            {
              autor: 'asistente',
              texto:
                'No pude consultar el manual en este momento. Revisa tu conexión y vuelve a preguntar.',
              error: true,
            },
          ]);
          this.servicio.pensando.set(false);
        },
      });
  }

  private cargarCatalogo(): void {
    const ruta = this.rutaActual();
    if (this.rutaDelCatalogo === ruta && this.catalogo()) return;
    this.rutaDelCatalogo = ruta;
    this.servicio
      .catalogo(ruta)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (catalogo) => this.catalogo.set(catalogo),
        error: () => this.catalogo.set({ temas: [], sugerencias: [], conIa: false }),
      });
  }
}
