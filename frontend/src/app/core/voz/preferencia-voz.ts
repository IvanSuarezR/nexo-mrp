const CLAVE = 'nexomrp.voz';

export interface PreferenciaVoz {
  /** Nombre de la voz del dispositivo; null usa la que el sistema elija para español. */
  voz: string | null;
  velocidad: number;
}

export const VOZ_PREDETERMINADA: PreferenciaVoz = { voz: null, velocidad: 1 };

export function leerPreferenciaVoz(): PreferenciaVoz {
  try {
    return { ...VOZ_PREDETERMINADA, ...JSON.parse(localStorage.getItem(CLAVE) ?? '{}') };
  } catch {
    return VOZ_PREDETERMINADA;
  }
}

/** Las voces son de cada dispositivo: la elección se guarda aquí y no en la cuenta. */
export function guardarPreferenciaVoz(preferencia: PreferenciaVoz): void {
  try {
    localStorage.setItem(CLAVE, JSON.stringify(preferencia));
  } catch {
    // Sin almacenamiento la elección dura hasta recargar.
  }
}

/** Lee un texto en voz alta con la voz y la velocidad que eligió la persona. */
export function hablar(texto: string): void {
  if (!('speechSynthesis' in window)) {
    return;
  }
  const { voz, velocidad } = leerPreferenciaVoz();
  const lectura = new SpeechSynthesisUtterance(texto);
  lectura.lang = 'es-ES';
  lectura.rate = velocidad;
  const elegida = window.speechSynthesis.getVoices().find((v) => v.name === voz);
  if (elegida) {
    lectura.voice = elegida;
    lectura.lang = elegida.lang;
  }
  window.speechSynthesis.cancel();
  window.speechSynthesis.speak(lectura);
}
