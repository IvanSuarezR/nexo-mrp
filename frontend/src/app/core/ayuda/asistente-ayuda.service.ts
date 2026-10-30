import { HttpClient } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import { SessionResetService } from '@core/auth/session-reset.service';

export interface TemaAyuda {
  id: string;
  titulo: string;
  ruta: string | null;
  pantalla: string | null;
  enLaWeb: boolean;
  vinetas: boolean;
  pasos: string[];
}

export interface CatalogoAyuda {
  temas: TemaAyuda[];
  sugerencias: string[];
  conIa: boolean;
}

export interface RespuestaAyuda {
  respuesta: string;
  motor: 'IA' | 'LOCAL';
  temas: TemaAyuda[];
  sugerencias: string[];
  bloqueado: { tema: string; motivo: MotivoBloqueo; explicacion: string } | null;
}

/** Por qué la persona no puede hacer una tarea: su nivel, los permisos de su rol o el plan. */
export type MotivoBloqueo = 'NIVEL' | 'PERMISO' | 'PLAN';

export interface MensajeAyuda {
  autor: 'persona' | 'asistente';
  texto: string;
  temas?: TemaAyuda[];
  sugerencias?: string[];
  motor?: 'IA' | 'LOCAL';
  bloqueo?: MotivoBloqueo;
  error?: boolean;
}

/** Conversación con el asistente del manual. Vive mientras dura la sesión. */
@Injectable({ providedIn: 'root' })
export class AsistenteAyudaService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/api/ayuda`;

  readonly abierto = signal(false);
  readonly mensajes = signal<MensajeAyuda[]>([]);
  readonly pensando = signal(false);

  constructor() {
    // Al cerrar la sesión no debe quedar la conversación de otra persona.
    inject(SessionResetService).register(() => {
      this.abierto.set(false);
      this.mensajes.set([]);
      this.pensando.set(false);
    });
  }

  catalogo(ruta: string): Observable<CatalogoAyuda> {
    return this.http.get<CatalogoAyuda>(this.url, { params: { canal: 'web', ruta } });
  }

  preguntar(pregunta: string): Observable<RespuestaAyuda> {
    const historial = this.mensajes()
      .filter((m) => !m.error)
      .slice(-6)
      .map((m) => ({ rol: m.autor, texto: m.texto.slice(0, 1500) }));
    return this.http.post<RespuestaAyuda>(`${this.url}/preguntar`, { pregunta, canal: 'web', historial });
  }
}

/** Escapa el HTML y convierte **negritas** y saltos de línea; el resto se muestra como texto. */
export function formatearRespuesta(texto: string): string {
  const seguro = texto
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;');
  return seguro.replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>').replace(/\n/g, '<br>');
}

/** Etiqueta de una respuesta bloqueada, con el motivo en palabras. */
export function textoBloqueo(motivo: MotivoBloqueo): string {
  switch (motivo) {
    case 'NIVEL':
      return 'No disponible para tu nivel';
    case 'PERMISO':
      return 'Tu rol no tiene este permiso';
    case 'PLAN':
      return 'No incluido en tu plan';
  }
}
