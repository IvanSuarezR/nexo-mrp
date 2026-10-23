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