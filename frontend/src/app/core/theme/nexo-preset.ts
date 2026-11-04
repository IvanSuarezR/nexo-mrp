import { definePreset } from '@primeuix/themes';
import Aura from '@primeuix/themes/aura';

const focusRing = {
  width: '2px',
  style: 'solid',
  color: 'color-mix(in srgb, {primary.color}, transparent 75%)',
  offset: '0',
  shadow: 'none',
};

const severityTokens = (bg: string, fg: string, border: string, closeHover: string) => ({
  background: bg,
  borderColor: border,
  color: fg,
  detailColor: fg,
  shadow: '0 4px 12px rgba(15, 23, 42, 0.10)',
  closeButtonHoverBackground: closeHover,
  closeButtonFocusRing: { color: border, shadow: 'none' },
});

const tagSeverity = (bg: string, fg: string) => ({ background: bg, color: fg });

// Superficies del modo oscuro: las mismas que usan los tokens de styles.scss (card, app-bg, line).
const darkSurface = {
  0: '#ffffff',
  50: '#f1f5f9',
  100: '#e2e8f0',
  200: '#cbd5e1',
  300: '#94a3b8',
  400: '#6b7b95',
  500: '#4b5a74',
  600: '#34445f',
  700: '#26334d',
  800: '#1b263d',
  900: '#111a2e',
  950: '#0b1120',
};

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
          mutedColor: '#586880',
          hoverMutedColor: '#475569',
        },
        content: {
          background: '#FFFFFF',
          hoverBackground: '#F8FAFC',
          borderColor: '#E2E8F0',
          color: '#0F172A',
          hoverColor: '#0F172A',
        },
        formField: {
          borderColor: '#E2E8F0',
          hoverBorderColor: '#CBD5E1',
          focusBorderColor: '{primary.color}',
        },
        overlay: {
          select: { borderColor: '#E2E8F0' },
          popover: { borderColor: '#E2E8F0' },
          modal: { background: '#FFFFFF', borderColor: '#E2E8F0', color: '#0F172A' },
        },
      },
      dark: {
        surface: darkSurface,
        primary: {
          color: '{primary.400}',
          contrastColor: '#0B1120',
          hoverColor: '{primary.300}',
          activeColor: '{primary.200}',
        },
        highlight: {
          background: 'color-mix(in srgb, {primary.400}, transparent 84%)',
          focusBackground: 'color-mix(in srgb, {primary.400}, transparent 76%)',
          color: 'rgba(255, 255, 255, 0.92)',
          focusColor: 'rgba(255, 255, 255, 0.92)',
        },
        text: {
          color: '#E6EDF7',
          hoverColor: '#FFFFFF',
          mutedColor: '#94A3B8',
          hoverMutedColor: '#CBD5E1',
        },
        content: {
          background: '#111A2E',
          hoverBackground: '#162036',
          borderColor: '#23304A',
          color: '#E6EDF7',
          hoverColor: '#FFFFFF',
        },
        formField: {
          background: '#0E1628',
          disabledBackground: '#1B263D',
          filledBackground: '#162036',
          filledHoverBackground: '#162036',
          filledFocusBackground: '#162036',
          borderColor: '#2A3854',
          hoverBorderColor: '#3B4B6B',
          focusBorderColor: '{primary.color}',
          invalidBorderColor: '#F87171',
          color: '#E6EDF7',
          disabledColor: '#6B7B95',
          placeholderColor: '#8391A8',
          invalidPlaceholderColor: '#FCA5A5',
          floatLabelColor: '#94A3B8',
          floatLabelFocusColor: '{primary.color}',
          iconColor: '#94A3B8',
        },
        overlay: {
          select: { background: '#111A2E', borderColor: '#23304A', color: '#E6EDF7' },
          popover: { background: '#111A2E', borderColor: '#23304A', color: '#E6EDF7' },
          modal: { background: '#111A2E', borderColor: '#23304A', color: '#E6EDF7' },
        },
        mask: { background: 'rgba(2, 6, 23, 0.7)', color: '{surface.200}' },
      },
    },
  },
  components: {
    togglebutton: {
      colorScheme: {
        light: { root: { color: '#586880' } },
        dark: { root: { color: '#94A3B8' } },
      },
    },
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
    inputtext: { root: { borderRadius: '0.375rem' } },
    textarea: { root: { borderRadius: '0.375rem' } },
    select: { root: { borderRadius: '0.375rem' }, overlay: { borderRadius: '0.5rem' } },
    multiselect: { root: { borderRadius: '0.375rem' }, overlay: { borderRadius: '0.5rem' } },
    datepicker: { panel: { borderRadius: '0.5rem' } },
    dialog: {
      root: {
        borderRadius: '0.5rem',
        shadow: '0 10px 25px rgba(15, 23, 42, 0.10)',
      },
      title: { fontSize: '1.125rem', fontWeight: '600' },
    },
    toast: {
      root: { borderRadius: '0.5rem' },
      colorScheme: {
        light: {
          success: severityTokens('#F0FDF4', '#16A34A', '#16A34A', 'rgba(15, 23, 42, 0.06)'),
          warn: severityTokens('#FFFBEB', '#B45309', '#F59E0B', 'rgba(15, 23, 42, 0.06)'),
          error: severityTokens('#FEF2F2', '#DC2626', '#DC2626', 'rgba(15, 23, 42, 0.06)'),
          info: severityTokens('#EFF6FF', '#2563EB', '#2563EB', 'rgba(15, 23, 42, 0.06)'),
        },
        dark: {
          success: severityTokens('#0F2A22', '#6EE7B7', '#10B981', 'rgba(255, 255, 255, 0.08)'),
          warn: severityTokens('#2B2210', '#FCD34D', '#F59E0B', 'rgba(255, 255, 255, 0.08)'),
          error: severityTokens('#2D1418', '#FCA5A5', '#EF4444', 'rgba(255, 255, 255, 0.08)'),
          info: severityTokens('#132240', '#93C5FD', '#3B82F6', 'rgba(255, 255, 255, 0.08)'),
        },
      },
    },
    message: {
      root: { borderRadius: '0.5rem' },
      colorScheme: {
        light: {
          success: severityTokens('#F0FDF4', '#16A34A', '#16A34A', 'rgba(15, 23, 42, 0.06)'),
          warn: severityTokens('#FFFBEB', '#B45309', '#F59E0B', 'rgba(15, 23, 42, 0.06)'),
          error: severityTokens('#FEF2F2', '#DC2626', '#DC2626', 'rgba(15, 23, 42, 0.06)'),
          info: severityTokens('#EFF6FF', '#2563EB', '#2563EB', 'rgba(15, 23, 42, 0.06)'),
        },
        dark: {
          success: severityTokens('#0F2A22', '#6EE7B7', '#10B981', 'rgba(255, 255, 255, 0.08)'),
          warn: severityTokens('#2B2210', '#FCD34D', '#F59E0B', 'rgba(255, 255, 255, 0.08)'),
          error: severityTokens('#2D1418', '#FCA5A5', '#EF4444', 'rgba(255, 255, 255, 0.08)'),
          info: severityTokens('#132240', '#93C5FD', '#3B82F6', 'rgba(255, 255, 255, 0.08)'),
        },
      },
    },
    tag: {
      root: { borderRadius: '0.375rem' },
      colorScheme: {
        light: {
          success: tagSeverity('#F0FDF4', '#15803D'),
          warn: tagSeverity('#FFFBEB', '#B45309'),
          danger: tagSeverity('#FEF2F2', '#DC2626'),
          info: tagSeverity('#EFF6FF', '#2563EB'),
        },
        dark: {
          success: tagSeverity('#0F2A22', '#6EE7B7'),
          warn: tagSeverity('#2B2210', '#FCD34D'),
          danger: tagSeverity('#2D1418', '#FCA5A5'),
          info: tagSeverity('#132240', '#93C5FD'),
        },
      },
    },
    datatable: {
      headerCell: { padding: '0.625rem 1rem' },
      bodyCell: { padding: '0.625rem 1rem' },
      colorScheme: {
        light: {
          headerCell: { background: '#F8FAFC', color: '#64748B', borderColor: '#E2E8F0' },
          row: { hoverBackground: '#F8FAFC' },
        },
        dark: {
          headerCell: { background: '#162036', color: '#94A3B8', borderColor: '#23304A' },
          row: { hoverBackground: '#162036' },
        },
      },
    },
    treetable: {
      headerCell: { padding: '0.625rem 1rem' },
      bodyCell: { padding: '0.625rem 1rem' },
      colorScheme: {
        light: { headerCell: { background: '#F8FAFC', color: '#64748B', borderColor: '#E2E8F0' } },
        dark: { headerCell: { background: '#162036', color: '#94A3B8', borderColor: '#23304A' } },
      },
    },
  },
});
