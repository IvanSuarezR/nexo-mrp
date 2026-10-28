import { DOCUMENT } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { MessageService } from 'primeng/api';
import { TranslateService } from '@ngx-translate/core';
import { catchError, map, Observable, of, switchMap, tap } from 'rxjs';
import { environment } from '@env/environment';
import {
  contrastText,
  DEFAULT_TENANT_UI_CONFIG,
  PublicTenantUiConfig,
  TenantUiConfig,
} from './tenant-ui-config.model';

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
    root.dataset['theme'] = config.modoTema === 'OSCURO' ? 'dark' : 'light';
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