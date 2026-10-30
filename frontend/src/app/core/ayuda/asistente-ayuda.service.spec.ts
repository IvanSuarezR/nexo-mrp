import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, describe, expect, it } from 'vitest';
import { environment } from '@env/environment';
import { SessionResetService } from '@core/auth/session-reset.service';
import { AsistenteAyudaService, formatearRespuesta, textoBloqueo } from './asistente-ayuda.service';

describe('AsistenteAyudaService', () => {
  afterEach(() => TestBed.resetTestingModule());

  it('envía la pregunta con el canal web y los últimos turnos de la conversación', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const servicio = TestBed.inject(AsistenteAyudaService);
    const http = TestBed.inject(HttpTestingController);
    servicio.mensajes.set([
      { autor: 'persona', texto: '¿Cómo creo un artículo?' },
      { autor: 'asistente', texto: 'Pulsa **Nuevo artículo**.' },
    ]);

    servicio.preguntar('¿y para editarlo?').subscribe();
    const peticion = http.expectOne(`${environment.apiUrl}/api/ayuda/preguntar`);
    expect(peticion.request.body).toEqual({
      pregunta: '¿y para editarlo?',
      canal: 'web',
      historial: [
        { rol: 'persona', texto: '¿Cómo creo un artículo?' },
        { rol: 'asistente', texto: 'Pulsa **Nuevo artículo**.' },
      ],
    });
    peticion.flush({ respuesta: 'ok', motor: 'LOCAL', temas: [], sugerencias: [], bloqueado: null });
    http.verify();
  });

  it('al cerrar la sesión olvida la conversación', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const servicio = TestBed.inject(AsistenteAyudaService);
    servicio.abierto.set(true);
    servicio.mensajes.set([{ autor: 'persona', texto: 'hola' }]);
    TestBed.inject(SessionResetService).resetAll();
    expect(servicio.abierto()).toBe(false);
    expect(servicio.mensajes()).toEqual([]);
  });

  it('muestra negritas y saltos de línea sin interpretar el HTML de la respuesta', () => {
    expect(formatearRespuesta('Pulsa **Guardar**\n<script>x</script>')).toBe(
      'Pulsa <strong>Guardar</strong><br>&lt;script&gt;x&lt;/script&gt;',
    );
  });

  it('dice por qué una tarea no está disponible', () => {
    expect(textoBloqueo('NIVEL')).toBe('No disponible para tu nivel');
    expect(textoBloqueo('PERMISO')).toBe('Tu rol no tiene este permiso');
    expect(textoBloqueo('PLAN')).toBe('No incluido en tu plan');
  });
});
