import { ChangeDetectionStrategy, Component, computed, inject, OnInit, signal } from '@angular/core';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { MessageService } from 'primeng/api';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { catchError, of, switchMap } from 'rxjs';
import {
  DEFAULT_TENANT_UI_CONFIG,
  hasReadableContrast,
  MenuItemPreference,
  TenantUiConfig,
} from '@core/theme/tenant-ui-config.model';
import { TenantThemeService } from '@core/theme/tenant-theme.service';
import { LayoutService } from '../../../../layout/layout.service';
import { SIDEBAR_MENU } from '../../../../layout/sidebar/sidebar-menu.config';
import { TenantUiConfigService, TenantUiConfigUpdate } from '../services/tenant-ui-config.service';

interface EditableMenuItem {
  key: string;
  label: string;
  group: string;
  visible: boolean;
  orden: number;
}

const contrastValidator: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const value = String(control.value ?? '');
  if (!/^#[0-9a-fA-F]{6}$/.test(value)) return null;
  return hasReadableContrast(value) ? null : { contrast: true };
};

@Component({
  selector: 'app-personalizacion',
  standalone: true,
  imports: [ReactiveFormsModule, TranslatePipe],
  templateUrl: './personalizacion.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Personalizacion implements OnInit {
  private readonly configService = inject(TenantUiConfigService);
  private readonly theme = inject(TenantThemeService);
  private readonly layout = inject(LayoutService);
  private readonly messages = inject(MessageService);
  private readonly translations = inject(TranslateService);

  protected readonly config = signal<TenantUiConfig>(DEFAULT_TENANT_UI_CONFIG);
  protected readonly menuItems = signal<EditableMenuItem[]>([]);
  protected readonly logoFile = signal<File | null>(null);
  protected readonly resetLogoRequested = signal(false);
  protected readonly logoError = signal('');
  protected readonly busy = signal(false);
  protected readonly preview = this.theme.config;
  protected readonly logoSrc = this.theme.logoSrc;
  protected readonly orderedMenu = computed(() => [...this.menuItems()].sort((a, b) => a.orden - b.orden));

  protected readonly form = new FormGroup({
    colorPrimario: new FormControl(DEFAULT_TENANT_UI_CONFIG.colorPrimario, {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/^#[0-9a-fA-F]{6}$/), contrastValidator],
    }),
    colorSecundario: new FormControl(DEFAULT_TENANT_UI_CONFIG.colorSecundario, {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/^#[0-9a-fA-F]{6}$/), contrastValidator],
    }),
    colorAcento: new FormControl(DEFAULT_TENANT_UI_CONFIG.colorAcento, {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/^#[0-9a-fA-F]{6}$/), contrastValidator],
    }),
    modoTema: new FormControl<TenantUiConfig['modoTema']>('CLARO', { nonNullable: true }),
    idiomaDefecto: new FormControl<TenantUiConfig['idiomaDefecto']>('es', { nonNullable: true }),
    posicionMenu: new FormControl<TenantUiConfig['posicionMenu']>('LATERAL', { nonNullable: true }),
    menuColapsado: new FormControl(false, { nonNullable: true }),
  });

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.busy.set(true);
    this.configService.get().subscribe({
      next: (config) => {
        this.config.set(config);
        this.form.patchValue(config);
        this.setMenuItems(config);
        this.theme.apply(config);
        this.layout.setCollapsed(config.menuColapsado);
        this.busy.set(false);
      },
      error: () => {
        this.messages.add({ severity: 'error', summary: this.translate('CUSTOMIZATION.saveError') });
        this.busy.set(false);
      },
    });
  }

  protected onFieldChange(): void {
    if (this.form.controls.posicionMenu.value === 'SUPERIOR'
        && this.form.controls.menuColapsado.value) {
      this.form.controls.menuColapsado.setValue(false, { emitEvent: false });
    }
    const draft = this.draftConfig();
    if (!this.colorsHaveReadableContrast(draft)) return;
    this.theme.preview(draft);
    this.layout.setCollapsed(draft.menuColapsado);
  }

  protected hasContrastError(): boolean {
    const controls = this.form.controls;
    return controls.colorPrimario.hasError('contrast')
      || controls.colorSecundario.hasError('contrast')
      || controls.colorAcento.hasError('contrast');
  }

  private colorsHaveReadableContrast(config: TenantUiConfig): boolean {
    return [config.colorPrimario, config.colorSecundario, config.colorAcento]
      .every((color) => /^#[0-9a-fA-F]{6}$/.test(color) && hasReadableContrast(color));
  }

  protected onColorInput(
    field: 'colorPrimario' | 'colorSecundario' | 'colorAcento',
    value: string,
  ): void {
    this.form.controls[field].setValue(value.toUpperCase());
    this.form.controls[field].markAsTouched();
    if (this.form.controls[field].valid) {
      this.onFieldChange();
    }
  }

  protected toggleMenuItem(key: string, visible: boolean): void {
    this.menuItems.update((items) => items.map((item) => item.key === key ? { ...item, visible } : item));
    this.theme.preview(this.draftConfig());
  }

  protected moveMenuItem(key: string, direction: -1 | 1): void {
    const ordered = this.orderedMenu();
    const index = ordered.findIndex((item) => item.key === key);
    const targetIndex = index + direction;
    if (index < 0 || targetIndex < 0 || targetIndex >= ordered.length) return;
    if (ordered[index].group !== ordered[targetIndex].group) return;
    const reordered = [...ordered];
    [reordered[index], reordered[targetIndex]] = [reordered[targetIndex], reordered[index]];
    this.menuItems.set(reordered.map((item, order) => ({ ...item, orden: order })));
    this.theme.preview(this.draftConfig());
  }

  protected async onLogoSelected(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    this.logoError.set('');
    if (!file) return;
    if (file.size > 2 * 1024 * 1024 || !(await this.isSupportedLogo(file))) {
      this.logoError.set(this.translate('CUSTOMIZATION.invalidLogo'));
      input.value = '';
      return;
    }
    this.logoFile.set(file);
    this.resetLogoRequested.set(false);
    this.theme.previewLogo(file);
  }

  protected requestLogoReset(): void {
    this.logoFile.set(null);
    this.resetLogoRequested.set(true);
    this.theme.clearLogoPreview();
  }

  protected save(): void {
    if (this.form.invalid || this.busy()) {
      this.form.markAllAsTouched();
      return;
    }
    this.busy.set(true);
    const request = this.toUpdateRequest();
    this.configService.update(request).pipe(
      switchMap((updated) => {
        const logoFile = this.logoFile();
        if (logoFile) return this.configService.uploadLogo(logoFile);
        if (this.resetLogoRequested()) return this.configService.resetLogo();
        return of(updated);
      }),
      catchError((error) => {
        this.messages.add({
          severity: 'error',
          summary: error.error?.message ?? this.translate('CUSTOMIZATION.saveError'),
        });
        return of(null);
      }),
    ).subscribe((updated) => {
      this.busy.set(false);
      if (!updated) return;
      this.config.set(updated);
      this.logoFile.set(null);
      this.resetLogoRequested.set(false);
      this.layout.setCollapsed(updated.menuColapsado);
      this.theme.loadAuthenticated().subscribe();
      this.messages.add({ severity: 'success', summary: this.translate('CUSTOMIZATION.saved') });
    });
  }

  protected resetDefaults(): void {
    this.busy.set(true);
    this.configService.reset().subscribe({
      next: (config) => {
        this.config.set(config);
        this.form.patchValue(config);
        this.setMenuItems(config);
        this.logoFile.set(null);
        this.resetLogoRequested.set(false);
        this.layout.setCollapsed(config.menuColapsado);
        this.theme.loadAuthenticated().subscribe();
        this.messages.add({ severity: 'success', summary: this.translate('CUSTOMIZATION.resetDone') });
        this.busy.set(false);
      },
      error: (error) => {
        this.messages.add({
          severity: 'error',
          summary: error.error?.message ?? this.translate('CUSTOMIZATION.saveError'),
        });
        this.busy.set(false);
      },
    });
  }

  private draftConfig(): TenantUiConfig {
    return {
      ...this.config(),
      ...this.form.getRawValue(),
      itemsMenu: this.menuPreferences(),
    };
  }

  private toUpdateRequest(): TenantUiConfigUpdate {
    const draft = this.draftConfig();
    return {
      colorPrimario: draft.colorPrimario,
      colorSecundario: draft.colorSecundario,
      colorAcento: draft.colorAcento,
      modoTema: draft.modoTema,
      idiomaDefecto: draft.idiomaDefecto,
      posicionMenu: draft.posicionMenu,
      menuColapsado: draft.menuColapsado,
      itemsMenu: draft.itemsMenu,
    };
  }

  private menuPreferences(): Record<string, MenuItemPreference> {
    return Object.fromEntries(this.menuItems().map((item) => [
      item.key,
      { visible: item.visible, orden: item.orden },
    ]));
  }

  private setMenuItems(config: TenantUiConfig): void {
    let order = 0;
    const options = SIDEBAR_MENU.flatMap((group) => group.items.map((item) => {
      const preference = config.itemsMenu[item.route];
      const fallbackOrder = order++;
      return {
        key: item.route,
        label: item.label,
        group: group.title,
        visible: preference?.visible ?? true,
        orden: preference?.orden ?? fallbackOrder,
      };
    }));
    this.menuItems.set(options);
  }

  private async isSupportedLogo(file: File): Promise<boolean> {
    const extension = file.name.split('.').pop()?.toLowerCase();
    if (!['png', 'jpg', 'jpeg', 'svg'].includes(extension ?? '')) return false;
    const bytes = new Uint8Array(await file.slice(0, 8).arrayBuffer());
    const png = bytes.length === 8 && bytes[0] === 0x89 && bytes[1] === 0x50
      && bytes[2] === 0x4e && bytes[3] === 0x47 && bytes[4] === 0x0d
      && bytes[5] === 0x0a && bytes[6] === 0x1a && bytes[7] === 0x0a;
    const jpeg = bytes.length >= 3 && bytes[0] === 0xff && bytes[1] === 0xd8 && bytes[2] === 0xff;
    if ((extension === 'png' && png) || ((extension === 'jpg' || extension === 'jpeg') && jpeg)) return true;
    if (extension !== 'svg') return false;
    const text = await file.text();
    return /^\s*(<\?xml[^>]*>\s*)?<svg\b/i.test(text)
      && !/<script\b|\bon\w+\s*=|javascript:|<foreignObject\b/i.test(text);
  }

  private translate(key: string): string {
    return String(this.translations.instant(key));
  }
}