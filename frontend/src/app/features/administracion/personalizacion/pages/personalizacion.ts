import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  OnDestroy,
  OnInit,
  signal,
} from '@angular/core';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { CdkDrag, CdkDragDrop, CdkDragHandle, CdkDragPlaceholder, CdkDropList, moveItemInArray } from '@angular/cdk/drag-drop';
import { MessageService } from 'primeng/api';
import { TooltipModule } from 'primeng/tooltip';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { catchError, of, switchMap } from 'rxjs';
import {
  contrastText,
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

type CampoColor = 'colorPrimario' | 'colorSecundario' | 'colorAcento';

interface TemaColor {
  id: string;
  colorPrimario: string;
  colorSecundario: string;
  colorAcento: string;
}

/** Temas listos: todos cumplen el contraste mínimo de 4.5:1 con su color de texto. */
export const TEMAS_COLOR: TemaColor[] = [
  { id: 'azul', colorPrimario: '#2563EB', colorSecundario: '#0F172A', colorAcento: '#F59E0B' },
  { id: 'esmeralda', colorPrimario: '#059669', colorSecundario: '#052E2B', colorAcento: '#F59E0B' },
  { id: 'indigo', colorPrimario: '#4F46E5', colorSecundario: '#1E1B4B', colorAcento: '#F472B6' },
  { id: 'vino', colorPrimario: '#9F1239', colorSecundario: '#2A0A12', colorAcento: '#F59E0B' },
  { id: 'naranja', colorPrimario: '#C2410C', colorSecundario: '#1C1917', colorAcento: '#FACC15' },
  { id: 'grafito', colorPrimario: '#334155', colorSecundario: '#0B0F19', colorAcento: '#22D3EE' },
  { id: 'turquesa', colorPrimario: '#0F766E', colorSecundario: '#042F2E', colorAcento: '#F97316' },
  { id: 'morado', colorPrimario: '#7C3AED', colorSecundario: '#1E103D', colorAcento: '#22C55E' },
  { id: 'claro', colorPrimario: '#2563EB', colorSecundario: '#F1F5F9', colorAcento: '#F59E0B' },
];

const HEX = /^#[0-9a-fA-F]{6}$/;

const contrastValidator: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const value = String(control.value ?? '');
  if (!HEX.test(value)) return null;
  return hasReadableContrast(value) ? null : { contrast: true };
};

@Component({
  selector: 'app-personalizacion',
  standalone: true,
  imports: [ReactiveFormsModule, TranslatePipe, TooltipModule, CdkDropList, CdkDrag, CdkDragHandle, CdkDragPlaceholder],
  templateUrl: './personalizacion.html',
  styles: [`
    .cdk-drag-preview {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      border-radius: 0.5rem;
      border: 1px solid var(--color-line);
      background: var(--color-card);
      box-shadow: 0 12px 24px rgba(15, 23, 42, 0.18);
      padding: 0.5rem 0.75rem;
    }
    .cdk-drop-list-dragging .cdk-drag:not(.cdk-drag-placeholder) {
      transition: transform 180ms cubic-bezier(0, 0, 0.2, 1);
    }
    .cdk-drag-animating {
      transition: transform 180ms cubic-bezier(0, 0, 0.2, 1);
    }
    @media (prefers-reduced-motion: reduce) {
      .cdk-drop-list-dragging .cdk-drag:not(.cdk-drag-placeholder),
      .cdk-drag-animating {
        transition: none;
      }
    }
  `],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Personalizacion implements OnInit, OnDestroy {
  private readonly configService = inject(TenantUiConfigService);
  private readonly theme = inject(TenantThemeService);
  private readonly layout = inject(LayoutService);
  private readonly messages = inject(MessageService);
  private readonly translations = inject(TranslateService);

  protected readonly temas = TEMAS_COLOR;
  protected readonly camposColor: { key: CampoColor; label: string; help: string }[] = [
    { key: 'colorPrimario', label: 'CUSTOMIZATION.primary', help: 'CUSTOMIZATION.primaryHelp' },
    { key: 'colorSecundario', label: 'CUSTOMIZATION.secondary', help: 'CUSTOMIZATION.secondaryHelp' },
    { key: 'colorAcento', label: 'CUSTOMIZATION.accent', help: 'CUSTOMIZATION.accentHelp' },
  ];
  protected readonly config = signal<TenantUiConfig>(DEFAULT_TENANT_UI_CONFIG);
  protected readonly menuItems = signal<EditableMenuItem[]>([]);
  protected readonly logoFile = signal<File | null>(null);
  protected readonly resetLogoRequested = signal(false);
  protected readonly logoError = signal('');
  protected readonly busy = signal(false);
  protected readonly coloresAbiertos = signal(false);
  protected readonly arrastrandoLogo = signal(false);
  protected readonly preview = this.theme.config;
  protected readonly logoSrc = this.theme.logoSrc;
  protected readonly orderedMenu = computed(() => [...this.menuItems()].sort((a, b) => a.orden - b.orden));

  /** Cambia con cada edición: los computed que leen el formulario dependen de él. */
  private readonly version = signal(0);

  protected readonly form = new FormGroup({
    colorPrimario: new FormControl(DEFAULT_TENANT_UI_CONFIG.colorPrimario, {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(HEX), contrastValidator],
    }),
    colorSecundario: new FormControl(DEFAULT_TENANT_UI_CONFIG.colorSecundario, {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(HEX), contrastValidator],
    }),
    colorAcento: new FormControl(DEFAULT_TENANT_UI_CONFIG.colorAcento, {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(HEX), contrastValidator],
    }),
    modoTema: new FormControl<TenantUiConfig['modoTema']>('CLARO', { nonNullable: true }),
    idiomaDefecto: new FormControl<TenantUiConfig['idiomaDefecto']>('es', { nonNullable: true }),
    posicionMenu: new FormControl<TenantUiConfig['posicionMenu']>('LATERAL', { nonNullable: true }),
    menuColapsado: new FormControl(false, { nonNullable: true }),
  });

  protected readonly borrador = computed(() => {
    this.version();
    return this.draftConfig();
  });

  protected readonly temaActivo = computed(() => {
    const b = this.borrador();
    return this.temas.find((t) => t.colorPrimario === b.colorPrimario.toUpperCase()
      && t.colorSecundario === b.colorSecundario.toUpperCase()
      && t.colorAcento === b.colorAcento.toUpperCase())?.id ?? null;
  });

  protected readonly menuPorGrupo = computed(() => {
    const grupos = new Map<string, EditableMenuItem[]>();
    for (const item of this.orderedMenu()) {
      grupos.set(item.group, [...(grupos.get(item.group) ?? []), item]);
    }
    return [...grupos.entries()].map(([titulo, items]) => ({ titulo, items }));
  });

  protected readonly visibles = computed(() => this.menuItems().filter((item) => item.visible).length);

  protected readonly sucio = computed(() => {
    const b = this.borrador();
    const guardado = this.config();
    return this.logoFile() !== null
      || this.resetLogoRequested()
      || JSON.stringify(this.comparable(b)) !== JSON.stringify(this.comparable(guardado));
  });

  /** Variables de la vista previa: se calculan aquí para mostrar claro u oscuro sin tocar la página. */
  protected readonly estiloVistaPrevia = computed(() => {
    const b = this.borrador();
    const guardado = this.config();
    const color = (campo: CampoColor) => (HEX.test(b[campo]) ? b[campo] : guardado[campo]);
    const oscuro = b.modoTema === 'OSCURO';
    const vars: Record<string, string> = {
      '--pv-fondo': oscuro ? '#0b1120' : '#eef2f7',
      '--pv-tarjeta': oscuro ? '#111a2e' : '#ffffff',
      '--pv-texto': oscuro ? '#e6edf7' : '#0f172a',
      '--pv-tenue': oscuro ? '#94a3b8' : '#64748b',
      '--pv-borde': oscuro ? '#23304a' : '#e2e8f0',
      '--pv-primario': color('colorPrimario'),
      '--pv-primario-texto': contrastText(color('colorPrimario')),
      '--pv-menu': color('colorSecundario'),
      '--pv-menu-texto': contrastText(color('colorSecundario')),
      '--pv-acento': color('colorAcento'),
      '--pv-acento-texto': contrastText(color('colorAcento')),
    };
    return Object.entries(vars).map(([k, v]) => `${k}: ${v}`).join('; ');
  });

  ngOnInit(): void {
    this.cargar();
  }

  ngOnDestroy(): void {
    // Lo que se previsualizó y no se guardó no debe quedar aplicado al salir de la pantalla.
    if (this.sucio()) {
      this.theme.loadAuthenticated().subscribe();
      this.layout.setCollapsed(this.config().menuColapsado);
    }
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
        this.version.update((v) => v + 1);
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
    this.version.update((v) => v + 1);
    const draft = this.draftConfig();
    if (!this.colorsHaveReadableContrast(draft)) return;
    this.theme.preview(draft);
    this.layout.setCollapsed(draft.menuColapsado);
  }

  protected elegir<K extends 'modoTema' | 'idiomaDefecto' | 'posicionMenu'>(
    campo: K,
    valor: TenantUiConfig[K],
  ): void {
    this.form.controls[campo].setValue(valor as never);
    this.onFieldChange();
  }

  protected aplicarTema(tema: TemaColor): void {
    this.form.patchValue({
      colorPrimario: tema.colorPrimario,
      colorSecundario: tema.colorSecundario,
      colorAcento: tema.colorAcento,
    });
    this.onFieldChange();
  }

  protected hasContrastError(): boolean {
    const controls = this.form.controls;
    return controls.colorPrimario.hasError('contrast')
      || controls.colorSecundario.hasError('contrast')
      || controls.colorAcento.hasError('contrast');
  }

  protected textoSobre(color: string): string {
    return HEX.test(color) ? contrastText(color) : '#000000';
  }

  private colorsHaveReadableContrast(config: TenantUiConfig): boolean {
    return [config.colorPrimario, config.colorSecundario, config.colorAcento]
      .every((color) => HEX.test(color) && hasReadableContrast(color));
  }

  protected onColorInput(field: CampoColor, value: string): void {
    this.form.controls[field].setValue(value.toUpperCase());
    this.form.controls[field].markAsTouched();
    if (this.form.controls[field].valid) {
      this.onFieldChange();
    } else {
      this.version.update((v) => v + 1);
    }
  }

  protected toggleMenuItem(key: string, visible: boolean): void {
    this.menuItems.update((items) => items.map((item) => item.key === key ? { ...item, visible } : item));
    this.version.update((v) => v + 1);
    this.theme.preview(this.draftConfig());
  }

  protected mostrarTodo(): void {
    this.menuItems.update((items) => items.map((item) => ({ ...item, visible: true })));
    this.version.update((v) => v + 1);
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
    this.version.update((v) => v + 1);
    this.theme.preview(this.draftConfig());
  }

  /** Reordena por arrastre dentro de un grupo; los grupos conservan su lugar. */
  protected soltarEnGrupo(grupo: string, evento: CdkDragDrop<EditableMenuItem[]>): void {
    if (evento.previousIndex === evento.currentIndex) return;
    const grupos = this.menuPorGrupo().map((g) => ({ titulo: g.titulo, items: [...g.items] }));
    const destino = grupos.find((g) => g.titulo === grupo);
    if (!destino) return;
    moveItemInArray(destino.items, evento.previousIndex, evento.currentIndex);
    this.menuItems.set(grupos.flatMap((g) => g.items).map((item, orden) => ({ ...item, orden })));
    this.version.update((v) => v + 1);
    this.theme.preview(this.draftConfig());
  }

  protected esPrimeroDelGrupo(key: string): boolean {
    return this.menuPorGrupo().some((g) => g.items[0]?.key === key);
  }

  protected esUltimoDelGrupo(key: string): boolean {
    return this.menuPorGrupo().some((g) => g.items[g.items.length - 1]?.key === key);
  }

  protected async onLogoSelected(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    await this.procesarLogo(file);
  }

  protected async onLogoDrop(event: DragEvent): Promise<void> {
    event.preventDefault();
    this.arrastrandoLogo.set(false);
    await this.procesarLogo(event.dataTransfer?.files?.[0]);
  }

  protected onLogoDragOver(event: DragEvent): void {
    event.preventDefault();
    this.arrastrandoLogo.set(true);
  }

  private async procesarLogo(file: File | undefined): Promise<void> {
    this.logoError.set('');
    if (!file) return;
    if (file.size > 2 * 1024 * 1024 || !(await this.isSupportedLogo(file))) {
      this.logoError.set(this.translate('CUSTOMIZATION.invalidLogo'));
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

  protected descartar(): void {
    const guardado = this.config();
    this.form.patchValue(guardado);
    this.setMenuItems(guardado);
    this.logoFile.set(null);
    this.resetLogoRequested.set(false);
    this.logoError.set('');
    this.version.update((v) => v + 1);
    this.theme.loadAuthenticated().subscribe();
    this.layout.setCollapsed(guardado.menuColapsado);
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
      this.version.update((v) => v + 1);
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
        this.version.update((v) => v + 1);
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

  private comparable(config: TenantUiConfig): Omit<TenantUiConfig, 'logoDisponible' | 'logoUrl' | 'actualizadoEn' | 'actualizadoPor'> {
    return {
      colorPrimario: config.colorPrimario.toUpperCase(),
      colorSecundario: config.colorSecundario.toUpperCase(),
      colorAcento: config.colorAcento.toUpperCase(),
      modoTema: config.modoTema,
      idiomaDefecto: config.idiomaDefecto,
      posicionMenu: config.posicionMenu,
      menuColapsado: config.menuColapsado,
      itemsMenu: Object.fromEntries(this.opcionesMenu(config).map((item) => [
        item.key,
        { visible: item.visible, orden: item.orden },
      ])),
    };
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
    this.menuItems.set(this.opcionesMenu(config));
  }

  /**
   * Opciones del menú de la empresa (sin las de la plataforma) con su preferencia guardada o, si no
   * hay, la posición por defecto.
   */
  private opcionesMenu(config: TenantUiConfig): EditableMenuItem[] {
    let order = 0;
    const deLaEmpresa = (roles?: readonly string[]) => !(roles?.length && roles.every((r) => r === 'SUPER_ADMIN'));
    return SIDEBAR_MENU.flatMap((group) => group.items.filter((item) => deLaEmpresa(item.roles)).map((item) => {
      const preference = config.itemsMenu?.[item.route];
      const fallbackOrder = order++;
      return {
        key: item.route,
        label: item.label,
        group: group.title,
        visible: preference?.visible ?? true,
        orden: preference?.orden ?? fallbackOrder,
      };
    }));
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
