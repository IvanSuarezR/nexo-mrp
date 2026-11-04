/** Lo que usa la app del reconocimiento de voz del navegador, que TypeScript aún no declara. */
interface Reconocimiento {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  onstart: () => void;
  onresult: (evento: { results: { transcript: string }[][] }) => void;
  onerror: () => void;
  onend: () => void;
  start(): void;
  stop(): void;
}

type ConstructorReconocimiento = new () => Reconocimiento;

export interface Escucha {
  detener(): void;
}

function constructorReconocimiento(): ConstructorReconocimiento | undefined {
  const ventana = window as unknown as Record<string, ConstructorReconocimiento | undefined>;
  return ventana['SpeechRecognition'] ?? ventana['webkitSpeechRecognition'];
}

export function vozDisponible(): boolean {
  return !!constructorReconocimiento();
}

/**
 * Escucha una frase y entrega el texto. Devuelve null si el navegador no permite dictar.
 * `alCambiar` avisa cuándo empieza y termina, también si falla o se niega el micrófono.
 */
export function escuchar(alTexto: (texto: string) => void, alCambiar: (activa: boolean) => void): Escucha | null {
  const Constructor = constructorReconocimiento();
  if (!Constructor) {
    return null;
  }
  const reconocimiento = new Constructor();
  reconocimiento.lang = 'es-ES';
  reconocimiento.interimResults = false;
  reconocimiento.maxAlternatives = 1;
  reconocimiento.onstart = () => alCambiar(true);
  reconocimiento.onresult = (evento) => {
    alCambiar(false);
    alTexto(evento.results[0][0].transcript);
  };
  reconocimiento.onerror = () => alCambiar(false);
  reconocimiento.onend = () => alCambiar(false);
  try {
    reconocimiento.start();
  } catch {
    alCambiar(false);
  }
  return { detener: () => reconocimiento.stop() };
}
