export type ThemeMode = 'CLARO' | 'OSCURO';
export type MenuPosition = 'LATERAL' | 'SUPERIOR';
export type TenantLanguage = 'es' | 'en';

export interface MenuItemPreference {
  visible: boolean;
  orden: number;
}

export interface TenantUiConfig {
  colorPrimario: string;
  colorSecundario: string;
  colorAcento: string;
  modoTema: ThemeMode;
  idiomaDefecto: TenantLanguage;
  posicionMenu: MenuPosition;
  menuColapsado: boolean;
  itemsMenu: Record<string, MenuItemPreference>;
  logoDisponible: boolean;
  logoUrl: string | null;
  actualizadoEn: string | null;
  actualizadoPor: string | null;
  /** Razón social de la empresa (solo en la configuración autenticada). */
  nombreEmpresa?: string | null;
}

export type PublicTenantUiConfig = Pick<
  TenantUiConfig,
  'colorPrimario' | 'colorSecundario' | 'colorAcento' | 'modoTema' | 'idiomaDefecto' | 'logoDisponible' | 'logoUrl'
>;

export const DEFAULT_TENANT_UI_CONFIG: TenantUiConfig = {
  colorPrimario: '#2563EB',
  colorSecundario: '#0F172A',
  colorAcento: '#F59E0B',
  modoTema: 'CLARO',
  idiomaDefecto: 'es',
  posicionMenu: 'LATERAL',
  menuColapsado: false,
  itemsMenu: {},
  logoDisponible: false,
  logoUrl: null,
  actualizadoEn: null,
  actualizadoPor: null,
};

export function contrastText(hexColor: string): string {
  const blackContrast = contrastRatio(hexColor, '#000000');
  const whiteContrast = contrastRatio(hexColor, '#FFFFFF');
  return blackContrast >= whiteContrast ? '#000000' : '#FFFFFF';
}

export function contrastRatio(background: string, foreground: string): number {
  if (!/^#[0-9a-fA-F]{6}$/.test(background) || !/^#[0-9a-fA-F]{6}$/.test(foreground)) {
    return 0;
  }
  const backgroundLuminance = luminance(background);
  const foregroundLuminance = luminance(foreground);
  return (Math.max(backgroundLuminance, foregroundLuminance) + 0.05)
    / (Math.min(backgroundLuminance, foregroundLuminance) + 0.05);
}

export function hasReadableContrast(hexColor: string): boolean {
  return contrastRatio(hexColor, contrastText(hexColor)) >= 4.5;
}

function luminance(hexColor: string): number {
  const channels = [1, 3, 5].map((start) =>
    Number.parseInt(hexColor.slice(start, start + 2), 16) / 255,
  );
  const linear = channels.map((channel) =>
    channel <= 0.04045 ? channel / 12.92 : ((channel + 0.055) / 1.055) ** 2.4,
  );
  return 0.2126 * linear[0] + 0.7152 * linear[1] + 0.0722 * linear[2];
}