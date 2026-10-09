import {
  ClasificacionAbc,
  OrigenArticulo,
  TipoArticulo,
} from '../../../shared/models/articulo.models';

export interface EtiquetaColor {
  label: string;
  badgeClass: string;
}

export const TIPO_ARTICULO_OPCIONES: TipoArticulo[] = [
  'PRODUCTO_TERMINADO',
  'SUBENSAMBLE',
  'COMPONENTE',
  'MATERIA_PRIMA',
];

export const CLASE_ABC_OPCIONES: ClasificacionAbc[] = ['A', 'B', 'C'];

export const TIPO_ARTICULO_LABELS: Record<TipoArticulo, EtiquetaColor> = {
  PRODUCTO_TERMINADO: {
    label: 'Producto terminado',
    badgeClass: 'bg-blue-50 text-blue-700 border-blue-200',
  },
  SUBENSAMBLE: {
    label: 'Subensamble',
    badgeClass: 'bg-purple-50 text-purple-700 border-purple-200',
  },
  COMPONENTE: {
    label: 'Componente',
    badgeClass: 'bg-orange-50 text-orange-700 border-orange-200',
  },
  MATERIA_PRIMA: {
    label: 'Materia prima',
    badgeClass: 'bg-slate-100 text-slate-700 border-slate-200',
  },
};

export const ORIGEN_ARTICULO_LABELS: Record<OrigenArticulo, string> = {
  FABRICADO: 'Fabricado',
  COMPRADO: 'Comprado',
  FANTASMA: 'Fantasma',
};

export const CLASE_ABC_COLORS: Record<ClasificacionAbc, string> = {
  A: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  B: 'bg-amber-50 text-amber-700 border-amber-200',
  C: 'bg-blue-50 text-blue-700 border-blue-200',
};
