import { DOCUMENT } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import { catchError, map, Observable, of, switchMap, tap } from 'rxjs';
import { environment } from '@env/environment';
import {
  DEFAULT_TENANT_UI_CONFIG,
  PublicTenantUiConfig,
  TenantUiConfig,
} from './tenant-ui-config.model';

@Injectable({ providedIn: 'root' })
export class TenantThemeService {
  private readonly http = inject(HttpClient);
  private readonly document = inject(DOCUMENT);
  private readonly translations = inject(TranslateService);
  private readonly apiUrl = `${environment.apiUrl}/api`;
  private readonly configState = signal<TenantUiConfig>(DEFAULT_TENANT_UI_CONFIG);
  private readonly logoState = signal<string | null>(null);
  private objectUrl: string | null = null;

  readonly config = this.configState.asReadonly();
  readonly logoSrc = this.logoState.asReadonly();
  readonly isDark = computed(() => this.configState().modoTema === 'OSCURO');

  loadAuthenticated(): Observable<TenantUiConfig> {
    return this.http.get<TenantUiConfig>(`${this.apiUrl}/tenant/ui-config`).pipe(
      switchMap((config) => this.loadLogo(config.logoDisponible, `${this.apiUrl}/tenant/ui-config/logo`).pipe(
        map(() => config),
      )),
      tap((config) => this.apply(config)),
      catchError(() => {
        this.apply(DEFAULT_TENANT_UI_CONFIG);
        return of(DEFAULT_TENANT_UI_CONFIG);
      }),
    );
  }

  loadPublic(): Observable<TenantUiConfig> {
    return this.http.get<PublicTenantUiConfig>(`${this.apiUrl}/public/tenant-ui-config`).pipe(
      switchMap((publicConfig) => {
        const config: TenantUiConfig = { ...DEFAULT_TENANT_UI_CONFIG, ...publicConfig };
        return this.loadLogo(
          publicConfig.logoDisponible,
          `${this.apiUrl}/public/tenant-ui-config/logo`,
        ).pipe(map(() => config));
      }),
      tap((config) => this.apply(config)),
      catchError(() => {
        this.apply(DEFAULT_TENANT_UI_CONFIG);
        return of(DEFAULT_TENANT_UI_CONFIG);
      }),
    );
  }

  apply(config: TenantUiConfig): void {
    this.configState.set(config);
    const root = this.document.documentElement;
    root.dataset['theme'] = config.modoTema === 'OSCURO' ? 'dark' : 'light';
    root.lang = config.idiomaDefecto;
    root.style.setProperty('--tenant-primary', config.colorPrimario);
    root.style.setProperty('--tenant-secondary', config.colorSecundario);
    root.style.setProperty('--tenant-accent', config.colorAcento);
    root.style.setProperty('--tenant-primary-contrast', this.contrastText(config.colorPrimario));
    root.style.setProperty('--tenant-secondary-contrast', this.contrastText(config.colorSecundario));
    root.style.setProperty('--tenant-accent-contrast', this.contrastText(config.colorAcento));
    root.style.setProperty('--p-primary-color', config.colorPrimario);
    root.style.setProperty('--p-primary-contrast-color', this.contrastText(config.colorPrimario));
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
      catchError(() => {
        this.logoState.set(null);
        return of(undefined);
      }),
    );
  }

  private releaseLogoUrl(): void {
    if (this.objectUrl) {
      URL.revokeObjectURL(this.objectUrl);
      this.objectUrl = null;
    }
  }

  private contrastText(hex: string): string {
    const red = Number.parseInt(hex.slice(1, 3), 16) / 255;
    const green = Number.parseInt(hex.slice(3, 5), 16) / 255;
    const blue = Number.parseInt(hex.slice(5, 7), 16) / 255;
    const channels = [red, green, blue].map((channel) =>
      channel <= 0.04045 ? channel / 12.92 : ((channel + 0.055) / 1.055) ** 2.4,
    );
    const luminance = 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2];
    return luminance > 0.179 ? '#000000' : '#FFFFFF';
  }
}