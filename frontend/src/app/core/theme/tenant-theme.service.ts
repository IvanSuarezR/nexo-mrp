import { DOCUMENT } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { MessageService } from 'primeng/api';
import { TranslateService } from '@ngx-translate/core';
import { catchError, map, Observable, of, switchMap, tap } from 'rxjs';
import { environment } from '@env/environment';
import type { TemaPreferido } from '@core/auth/auth.models';
import {
  contrastText,
  DEFAULT_TENANT_UI_CONFIG,
  PublicTenantUiConfig,
  TenantUiConfig,
} from './tenant-ui-config.model';

/** Última apariencia elegida en este navegador: evita el destello claro antes de cargar la sesión. */
export const TEMA_KEY = 'nexomrp.tema';

function leerTemaGuardado(): TemaPreferido {
  try {
    const valor = localStorage.getItem(TEMA_KEY);
    return valor === 'CLARO' || valor === 'OSCURO' || valor === 'SISTEMA' ? valor : 'EMPRESA';
  } catch {
    return 'EMPRESA';
  }
}

@Injectable({ providedIn: 'root' })
export class TenantThemeService {
  private readonly http = inject(HttpClient);
  private readonly document = inject(DOCUMENT);
  private readonly messages = inject(MessageService);
  private readonly translations = inject(TranslateService);
  private readonly apiUrl = `${environment.apiUrl}/api`;
  private readonly configState = signal<TenantUiConfig>(DEFAULT_TENANT_UI_CONFIG);
  private readonly logoState = signal<string | null>(null);
  private readonly lastLoadWasPublic = signal(false);
  readonly loadError = signal(false);
  private objectUrl: string | null = null;

  readonly config = this.configState.asReadonly();
  readonly logoSrc = this.logoState.asReadonly();

  /** Apariencia que eligió la persona; EMPRESA respeta la personalización de su empresa. */
  private readonly temaState = signal<TemaPreferido>(leerTemaGuardado());
  private readonly sistemaOscuro = signal(false);
  readonly tema = this.temaState.asReadonly();
  /** Modo que se ve en pantalla después de combinar la elección personal y la de la empresa. */
  readonly modoEfectivo = computed<'CLARO' | 'OSCURO'>(() => {
    switch (this.temaState()) {
      case 'CLARO':
        return 'CLARO';
      case 'OSCURO':
        return 'OSCURO';
      case 'SISTEMA':
        return this.sistemaOscuro() ? 'OSCURO' : 'CLARO';
      default:
        return this.configState().modoTema;
    }
  });

  constructor() {
    const consulta = this.document.defaultView?.matchMedia?.('(prefers-color-scheme: dark)');
    if (consulta) {
      this.sistemaOscuro.set(consulta.matches);
      consulta.addEventListener?.('change', (evento) => {
        this.sistemaOscuro.set(evento.matches);
        this.aplicarModo();
      });
    }
    this.aplicarModo();
  }

  /** Aplica la apariencia elegida sin esperar al servidor; la guarda en este navegador. */
  establecerTema(tema: TemaPreferido): void {
    this.temaState.set(tema);
    try {
      localStorage.setItem(TEMA_KEY, tema);
    } catch {
      // Sin almacenamiento local (modo privado) la elección vale para esta sesión.
    }
    this.aplicarModo();
  }

  private aplicarModo(): void {
    this.document.documentElement.dataset['theme'] = this.modoEfectivo() === 'OSCURO' ? 'dark' : 'light';
  }

  loadAuthenticated(): Observable<TenantUiConfig> {
    this.lastLoadWasPublic.set(false);
    this.loadError.set(false);
    return this.http.get<TenantUiConfig>(`${this.apiUrl}/tenant/ui-config`).pipe(
      switchMap((config) => this.loadLogo(config.logoDisponible, `${this.apiUrl}/tenant/ui-config/logo`).pipe(
        map(() => config),
      )),
      tap((config) => this.apply(config)),
      catchError(() => this.handleLoadError()),
    );
  }

  loadPublic(): Observable<TenantUiConfig> {
    this.lastLoadWasPublic.set(true);
    this.loadError.set(false);
    return this.http.get<PublicTenantUiConfig>(`${this.apiUrl}/public/tenant-ui-config`).pipe(
      switchMap((publicConfig) => {
        const config: TenantUiConfig = { ...DEFAULT_TENANT_UI_CONFIG, ...publicConfig };
        return this.loadLogo(
          publicConfig.logoDisponible,
          `${this.apiUrl}/public/tenant-ui-config/logo`,
        ).pipe(map(() => config));
      }),
      tap((config) => this.apply(config)),
      catchError(() => this.handleLoadError()),
    );
  }

  retryLoad(): Observable<TenantUiConfig> {
    return this.lastLoadWasPublic() ? this.loadPublic() : this.loadAuthenticated();
  }

  apply(config: TenantUiConfig): void {
    this.configState.set(config);
    const root = this.document.documentElement;
    this.aplicarModo();
    root.lang = config.idiomaDefecto;
    root.style.setProperty('--tenant-primary', config.colorPrimario);
    root.style.setProperty('--tenant-secondary', config.colorSecundario);
    root.style.setProperty('--tenant-accent', config.colorAcento);
    const primaryContrast = contrastText(config.colorPrimario);
    const secondaryContrast = contrastText(config.colorSecundario);
    const accentContrast = contrastText(config.colorAcento);
    root.style.setProperty('--tenant-primary-contrast', primaryContrast);
    root.style.setProperty('--tenant-secondary-contrast', secondaryContrast);
    root.style.setProperty('--tenant-accent-contrast', accentContrast);
    root.style.setProperty('--primary-contrast', primaryContrast);
    root.style.setProperty('--secondary-contrast', secondaryContrast);
    root.style.setProperty('--accent-contrast', accentContrast);
    root.style.setProperty('--p-primary-color', config.colorPrimario);
    root.style.setProperty('--p-primary-contrast-color', primaryContrast);
    root.style.setProperty('--p-primary-hover-color', config.colorSecundario);
    root.style.setProperty('--p-primary-active-color', config.colorSecundario);
    if (this.translations.getCurrentLang() !== config.idiomaDefecto) {
      this.translations.use(config.idiomaDefecto).subscribe();
    }
  }

  preview(config: TenantUiConfig): void {
    this.apply(config);
  }

  previewLogo(file: File): string {
    this.releaseLogoUrl();
    this.objectUrl = URL.createObjectURL(file);
    this.logoState.set(this.objectUrl);
    return this.objectUrl;
  }

  clearLogoPreview(): void {
    this.releaseLogoUrl();
    this.logoState.set(null);
  }

  private loadLogo(hasLogo: boolean, url: string): Observable<void> {
    this.releaseLogoUrl();
    if (!hasLogo) {
      this.logoState.set(null);
      return of(undefined);
    }
    return this.http.get(url, { responseType: 'blob' }).pipe(
      tap((blob) => {
        this.objectUrl = URL.createObjectURL(blob);
        this.logoState.set(this.objectUrl);
      }),
      map(() => undefined),
      // Sin logo la empresa conserva sus colores: no es motivo para descartar el tema.
      catchError(() => {
        this.logoState.set(null);
        return of(undefined);
      }),
    );
  }

  private handleLoadError(): Observable<TenantUiConfig> {
    this.apply(DEFAULT_TENANT_UI_CONFIG);
    this.logoState.set(null);
    this.loadError.set(true);
    this.messages.add({
      severity: 'error',
      summary: this.translations.instant('THEME.loadError'),
      detail: this.translations.instant('THEME.loadErrorDetail'),
    });
    return of(DEFAULT_TENANT_UI_CONFIG);
  }

  private releaseLogoUrl(): void {
    if (this.objectUrl) {
      URL.revokeObjectURL(this.objectUrl);
      this.objectUrl = null;
    }
  }

}