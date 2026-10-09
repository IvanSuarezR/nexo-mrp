import { definePreset } from '@primeuix/themes';
import Aura from '@primeuix/themes/aura';

const focusRing = {
  width: '2px',
  style: 'solid',
  color: 'rgba(37, 99, 235, 0.25)',
  offset: '0',
  shadow: 'none',
};

const fieldTokens = {
  borderRadius: '0.375rem',
  borderColor: '#E2E8F0',
  hoverBorderColor: '#CBD5E1',
  focusBorderColor: '#2563EB',
  focusRing,
};

const overlayTokens = {
  borderRadius: '0.5rem',
  borderColor: '#E2E8F0',
  shadow: '0 4px 12px rgba(15, 23, 42, 0.08)',
};

const severityTokens = (bg: string, fg: string, border: string) => ({
  background: bg,
  borderColor: border,
  color: fg,
  detailColor: fg,
  shadow: '0 4px 12px rgba(15, 23, 42, 0.10)',
  closeButtonHoverBackground: 'rgba(15, 23, 42, 0.06)',
  closeButtonFocusRing: { color: border, shadow: 'none' },
});

const tagSeverity = (bg: string, fg: string) => ({ background: bg, color: fg });

export const NexoPreset = definePreset(Aura, {
  semantic: {
    primary: {
      50: '#EFF6FF',
      100: '#DBEAFE',
      200: '#BFDBFE',
      300: '#93C5FD',
      400: '#60A5FA',
      500: '#3B82F6',
      600: '#2563EB',
      700: '#1D4ED8',
      800: '#1E40AF',
      900: '#1E3A8A',
      950: '#172554',
    },
    focusRing,
    colorScheme: {
      light: {
        surface: {
          0: '#FFFFFF',
          50: '#F8FAFC',
          100: '#F1F5F9',
          200: '#E2E8F0',
          300: '#CBD5E1',
          400: '#94A3B8',
          500: '#64748B',
          600: '#475569',
          700: '#334155',
          800: '#1E293B',
          900: '#0F172A',
          950: '#020617',
        },
        primary: {
          color: '{primary.600}',
          contrastColor: '#FFFFFF',
          hoverColor: '{primary.700}',
          activeColor: '{primary.800}',
        },
        highlight: {
          background: '{primary.50}',
          focusBackground: '{primary.100}',
          color: '{primary.700}',
          focusColor: '{primary.800}',
        },
        text: {
          color: '#0F172A',
          hoverColor: '#0F172A',
          mutedColor: '#64748B',
          hoverMutedColor: '#475569',
        },
        content: {
          background: '#FFFFFF',
          hoverBackground: '#F8FAFC',
          borderColor: '#E2E8F0',
          color: '#0F172A',
          hoverColor: '#0F172A',
        },
      },
    },
  },
  components: {
    button: {
      root: { borderRadius: '0.375rem' },
      colorScheme: {
        light: {
          root: {
            danger: {
              background: '#DC2626',
              hoverBackground: '#B91C1C',
              activeBackground: '#991B1B',
              borderColor: '#DC2626',
              hoverBorderColor: '#B91C1C',
              activeBorderColor: '#991B1B',
              color: '#FFFFFF',
              hoverColor: '#FFFFFF',
              activeColor: '#FFFFFF',
              focusRing: { color: 'rgba(220, 38, 38, 0.25)', shadow: 'none' },
            },
          },
        },
      },
    },
    inputtext: { root: fieldTokens },
    textarea: { root: fieldTokens },
    select: { root: fieldTokens, overlay: overlayTokens },
    multiselect: { root: fieldTokens, overlay: overlayTokens },
    datepicker: { panel: overlayTokens },
    dialog: {
      root: {
        background: '#FFFFFF',
        borderColor: '#E2E8F0',
        borderRadius: '0.5rem',
        color: '#0F172A',
        shadow: '0 10px 25px rgba(15, 23, 42, 0.10)',
      },
      title: { fontSize: '1.125rem', fontWeight: '600' },
    },
    toast: {
      root: { borderRadius: '0.5rem' },
      colorScheme: {
        light: {
          success: severityTokens('#F0FDF4', '#16A34A', '#16A34A'),
          warn: severityTokens('#FFFBEB', '#B45309', '#F59E0B'),
          error: severityTokens('#FEF2F2', '#DC2626', '#DC2626'),
          info: severityTokens('#EFF6FF', '#2563EB', '#2563EB'),
        },
      },
    },
    message: {
      root: { borderRadius: '0.5rem' },
      colorScheme: {
        light: {
          success: severityTokens('#F0FDF4', '#16A34A', '#16A34A'),
          warn: severityTokens('#FFFBEB', '#B45309', '#F59E0B'),
          error: severityTokens('#FEF2F2', '#DC2626', '#DC2626'),
          info: severityTokens('#EFF6FF', '#2563EB', '#2563EB'),
        },
      },
    },
    tag: {
      root: { borderRadius: '0.375rem' },
      colorScheme: {
        light: {
          success: tagSeverity('#F0FDF4', '#16A34A'),
          warn: tagSeverity('#FFFBEB', '#B45309'),
          danger: tagSeverity('#FEF2F2', '#DC2626'),
          info: tagSeverity('#EFF6FF', '#2563EB'),
        },
      },
    },
    datatable: {
      headerCell: {
        background: '#F8FAFC',
        color: '#64748B',
        borderColor: '#E2E8F0',
        padding: '0.625rem 1rem',
      },
      bodyCell: { padding: '0.625rem 1rem' },
      row: { hoverBackground: '#F8FAFC' },
    },
    treetable: {
      headerCell: {
        background: '#F8FAFC',
        color: '#64748B',
        borderColor: '#E2E8F0',
        padding: '0.625rem 1rem',
      },
      bodyCell: { padding: '0.625rem 1rem' },
    },
  },
});
