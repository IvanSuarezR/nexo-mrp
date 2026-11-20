import { DOCUMENT } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { DestroyRef, Injectable, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TranslateService } from '@ngx-translate/core';
import { PrimeNG } from 'primeng/config';
import { firstValueFrom } from 'rxjs';
import { PRIMENG_ES } from '../theme/primeng-es';
import { PRIMENG_EN } from './primeng-en';

/** Diccionario de la interfaz: texto en español → inglés. Los patrones llevan {0}, {1}... donde va un dato. */
export interface DiccionarioPantalla {
  textos: Record<string, string>;
  patrones: Record<string, string>;
}

interface Patron {
  regex: RegExp;
  destino: string;
  /** El trozo fijo más largo: si no aparece en el texto, ni se prueba la expresión. */
  pista: string;
}

const ATRIBUTOS = ['placeholder', 'title', 'aria-label', 'alt'];

/**
 * "{0} de {1}" calzaría con cualquier dato ("Biblioteca de cinco repisas"): un patrón que empieza y termina con un dato
 * necesita al menos seis letras fijas; uno que empieza o termina con texto fijo ya queda acotado.
 */
export function patronDemasiadoGeneral(origen: string): boolean {
  const letras = origen.replace(/\{\d+\}/g, '').replace(/[^A-Za-zÁÉÍÓÚáéíóúÑñ]/g, '').length;
  const abierto = /^\{\d+\}/.test(origen) && /\{\d+\}$/.test(origen);
  return abierto ? letras < 6 : letras < 2;
}
const SIN_TRADUCIR = 'script,style,textarea,code,pre,[translate="no"],.notranslate,[contenteditable="true"]';

/**
 * Requisito 5: la interfaz en inglés sin reescribir cada plantilla. Con el idioma en inglés, recorre la pantalla y cambia
 * cada texto fijo (y placeholder, title, aria-label) que está en el diccionario `/i18n/textos.en.json`; un observador
 * hace lo mismo con lo que Angular dibuja después. Los datos de la empresa (artículos, clientes) no están en el
 * diccionario y quedan como se escribieron. Al volver al español, se restaura lo original.
 *
 * El diccionario sale de `scripts/i18n/extraer_textos.py`, que además mide cuánto falta traducir.
 */
@Injectable({ providedIn: 'root' })
export class TraduccionPantalla {
  private readonly documento = inject(DOCUMENT);
  private readonly http = inject(HttpClient);
  private readonly traducciones = inject(TranslateService);
  private readonly primeng = inject(PrimeNG);
  private readonly destroyRef = inject(DestroyRef);

  private textos = new Map<string, string>();
  private patrones: Patron[] = [];
  private cargado: Promise<void> | null = null;
  private observador: MutationObserver | null = null;
  /** Lo que se cambió, para restaurarlo al volver al español. */
  private textosCambiados = new Map<Text, string>();
  private atributosCambiados = new Map<Element, Record<string, string>>();

  iniciar(): void {
    if (typeof MutationObserver === 'undefined') return;
    this.traducciones.onLangChange
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((e) => void this.aplicar(e.lang));
    void this.aplicar(this.traducciones.getCurrentLang());
  }

  /** Traducción de un texto suelto (para pruebas y para quien arme un texto en código). */
  traducir(texto: string): string | null {
    const limpio = texto.replace(/\s+/g, ' ').trim();
    if (!limpio) return null;
    const exacto = this.textos.get(limpio);
    if (exacto !== undefined) return exacto;
    for (const p of this.patrones) {
      if (p.pista && !limpio.includes(p.pista)) continue;
      const m = p.regex.exec(limpio);
      if (m) {
        // El dato puede ser otro texto conocido ("Suavizado exponencial…" dentro de "{0} · error medio ±{1}").
        return p.destino.replace(/\{(\d+)\}/g, (_, i: string) => {
          const dato = m[Number(i) + 1] ?? '';
          return this.textos.get(dato.trim()) ?? dato;
        });
      }
    }
    return null;
  }

  cargarDiccionario(diccionario: DiccionarioPantalla): void {
    this.textos = new Map(Object.entries(diccionario.textos ?? {}));
    this.patrones = Object.entries(diccionario.patrones ?? {})
      .filter(([origen]) => !patronDemasiadoGeneral(origen))
      .map(([origen, destino]) => {
        const trozos = origen.split(/\{\d+\}/);
        const cuerpo = origen
          .split(/(\{\d+\})/)
          .map((t) => (/^\{\d+\}$/.test(t) ? '(.+?)' : t.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')))
          .join('');
        return {
          regex: new RegExp(`^${cuerpo}$`),
          destino,
          pista: trozos.reduce((a, b) => (b.trim().length > a.length ? b.trim() : a), ''),
        };
      });
    // Los patrones más largos primero: "Recepción {0} registrada" antes que "{0} registrada".
    this.patrones.sort((a, b) => b.pista.length - a.pista.length);
  }

  private async aplicar(idioma: string | null | undefined): Promise<void> {
    if (idioma === 'en') {
      this.primeng.setTranslation(PRIMENG_EN);
      await this.cargar();
      if (this.traducciones.getCurrentLang() === 'en') this.activar();
    } else {
      this.primeng.setTranslation(PRIMENG_ES);
      this.desactivar();
    }
  }

  private cargar(): Promise<void> {
    this.cargado ??= firstValueFrom(this.http.get<DiccionarioPantalla>('/i18n/textos.en.json'))
      .then((d) => this.cargarDiccionario(d))
      .catch(() => {
        // Sin diccionario la pantalla sigue en español: mejor que mostrar un error.
        this.cargado = null;
      });
    return this.cargado;
  }

  private activar(): void {
    const cuerpo = this.documento.body;
    if (!cuerpo || this.observador) return;
    this.recorrer(cuerpo);
    this.observador = new MutationObserver((cambios) => {
      for (const cambio of cambios) {
        if (cambio.type === 'characterData') {
          this.traducirTexto(cambio.target as Text);
        } else if (cambio.type === 'attributes') {
          this.traducirAtributo(cambio.target as Element, cambio.attributeName ?? '');
        } else {
          cambio.addedNodes.forEach((n) => this.recorrer(n));
        }
      }
    });
    this.observador.observe(cuerpo, {
      subtree: true,
      childList: true,
      characterData: true,
      attributes: true,
      attributeFilter: ATRIBUTOS,
    });
  }

  private desactivar(): void {
    this.observador?.disconnect();
    this.observador = null;
    this.textosCambiados.forEach((original, nodo) => {
      if (nodo.isConnected) nodo.data = original;
    });
    this.atributosCambiados.forEach((originales, el) => {
      if (!el.isConnected) return;
      Object.entries(originales).forEach(([nombre, valor]) => el.setAttribute(nombre, valor));
    });
    this.textosCambiados.clear();
    this.atributosCambiados.clear();
  }

  private recorrer(nodo: Node): void {
    if (nodo.nodeType === Node.TEXT_NODE) {
      this.traducirTexto(nodo as Text);
      return;
    }
    if (nodo.nodeType !== Node.ELEMENT_NODE) return;
    const elemento = nodo as Element;
    if (elemento.matches(SIN_TRADUCIR)) return;
    ATRIBUTOS.forEach((a) => this.traducirAtributo(elemento, a));
    const caminante = this.documento.createTreeWalker(elemento, NodeFilter.SHOW_ELEMENT | NodeFilter.SHOW_TEXT, {
      acceptNode: (n) =>
        n.nodeType === Node.ELEMENT_NODE && (n as Element).matches(SIN_TRADUCIR)
          ? NodeFilter.FILTER_REJECT
          : NodeFilter.FILTER_ACCEPT,
    });
    let actual = caminante.nextNode();
    while (actual) {
      if (actual.nodeType === Node.TEXT_NODE) {
        this.traducirTexto(actual as Text);
      } else {
        const el = actual as Element;
        ATRIBUTOS.forEach((a) => this.traducirAtributo(el, a));
      }
      actual = caminante.nextNode();
    }
  }

  private traducirTexto(nodo: Text): void {
    const texto = nodo.data;
    if (!/[A-Za-zÁÉÍÓÚáéíóúÑñ]/.test(texto)) return;
    if (nodo.parentElement?.closest(SIN_TRADUCIR)) return;
    const traducido = this.traducir(texto);
    if (traducido === null || traducido === texto.trim()) return;
    // Angular pudo reescribir el nodo con un texto nuevo en español: ese es el original a restaurar.
    this.textosCambiados.set(nodo, texto);
    if (this.textosCambiados.size > 4000) this.olvidarDesconectados();
    const inicio = /^\s*/.exec(texto)?.[0] ?? '';
    const fin = /\s*$/.exec(texto)?.[0] ?? '';
    nodo.data = inicio + traducido + fin;
  }

  /** Lo que ya salió de la pantalla no hace falta restaurarlo: no se guarda para siempre. */
  private olvidarDesconectados(): void {
    this.textosCambiados.forEach((_, nodo) => {
      if (!nodo.isConnected) this.textosCambiados.delete(nodo);
    });
    this.atributosCambiados.forEach((_, el) => {
      if (!el.isConnected) this.atributosCambiados.delete(el);
    });
  }

  private traducirAtributo(elemento: Element, nombre: string): void {
    const valor = elemento.getAttribute(nombre);
    if (!valor) return;
    const traducido = this.traducir(valor);
    if (traducido === null || traducido === valor) return;
    const originales = this.atributosCambiados.get(elemento) ?? {};
    originales[nombre] = valor;
    this.atributosCambiados.set(elemento, originales);
    elemento.setAttribute(nombre, traducido);
  }
}
