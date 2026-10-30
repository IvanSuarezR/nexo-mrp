import { DOCUMENT } from '@angular/common';
import { inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';

export type SeccionPublica = 'inicio' | 'caracteristicas' | 'clientes' | 'planes' | 'contacto';

const SECCIONES: SeccionPublica[] = ['caracteristicas', 'clientes', 'planes', 'contacto'];
/** Alto del encabezado fijo: una sección cuenta como visible cuando su borde pasa por debajo. */
const MARGEN_ENCABEZADO = 120;

/**
 * Navegación por secciones de la página de inicio. El desplazamiento ocurre dentro del contenedor
 * del layout público (no en la ventana), por eso se hace aquí y no con el enrutador.
 */
@Injectable({ providedIn: 'root' })
export class SeccionesPublicas {
  private readonly document = inject(DOCUMENT);
  private readonly router = inject(Router);
  private contenedorObservado: HTMLElement | null = null;
  private cuadroPendiente = false;

  /** Sección marcada en el menú; ninguna fuera de la página de inicio y de la de planes. */
  readonly activa = signal<SeccionPublica | null>(null);

  ir(seccion: SeccionPublica): void {
    if (this.router.url.split(/[?#]/)[0] !== '/') {
      this.router.navigate(['/'], seccion === 'inicio' ? {} : { fragment: seccion });
      return;
    }
    this.desplazar(seccion);
  }

  desplazar(seccion: SeccionPublica, suave = true): void {
    const behavior: ScrollBehavior = suave ? 'smooth' : 'auto';
    if (seccion === 'inicio') {
      this.contenedor()?.scrollTo({ top: 0, behavior });
    } else {
      this.document.getElementById(seccion)?.scrollIntoView({ behavior, block: 'start' });
    }
    this.activa.set(seccion);
  }

  /** Marca en el menú la sección que el usuario está viendo mientras se desplaza. */
  observar(): void {
    this.dejarDeObservar();
    this.contenedorObservado = this.contenedor();
    this.contenedorObservado?.addEventListener('scroll', this.alDesplazar, { passive: true });
    this.actualizarActiva();
  }

  dejarDeObservar(): void {
    this.contenedorObservado?.removeEventListener('scroll', this.alDesplazar);
    this.contenedorObservado = null;
    this.activa.set(null);
  }

  private readonly alDesplazar = () => {
    if (this.cuadroPendiente) {
      return;
    }
    this.cuadroPendiente = true;
    requestAnimationFrame(() => {
      this.cuadroPendiente = false;
      this.actualizarActiva();
    });
  };

  private actualizarActiva(): void {
    const raiz = this.contenedorObservado;
    if (!raiz) {
      return;
    }
    const tope = raiz.getBoundingClientRect().top + MARGEN_ENCABEZADO;
    let actual: SeccionPublica = 'inicio';
    for (const id of SECCIONES) {
      const seccion = this.document.getElementById(id);
      if (seccion && seccion.getBoundingClientRect().top <= tope) {
        actual = id;
      }
    }
    // Al llegar al final, la última sección puede no alcanzar el borde superior.
    if (raiz.scrollTop + raiz.clientHeight >= raiz.scrollHeight - 4) {
      actual = SECCIONES[SECCIONES.length - 1];
    }
    this.activa.set(actual);
  }

  private contenedor(): HTMLElement | null {
    return this.document.querySelector<HTMLElement>('[data-desplazamiento-publico]');
  }
}
