import { TestBed } from '@angular/core/testing';
import { RegistroBitacora } from '@shared/models/bitacora.models';
import { BitacoraTabla } from './bitacora-tabla';

const REGISTRO: RegistroBitacora = {
  id: 7,
  fecha: '2026-11-03T15:00:00Z',
  usuario: 'rosa.justiniano@muebleschiquitanos.test',
  ip: '2600:1900:0:2100::3b',
  agente: 'Chrome',
  metodo: 'POST',
  ruta: '/api/reportes/asistente-ia/consultar',
  operacion: 'CREAR',
  accion: 'ReportesController.consultar',
  entidad: null,
  idEntidad: null,
  resultado: 200,
  datos: null,
  hash: 'abc123',
};

describe('BitacoraTabla', () => {
  it('muestra completos el usuario, la IP y la petición al desplegar un registro', () => {
    const fixture = TestBed.createComponent(BitacoraTabla);
    fixture.componentRef.setInput('registros', [REGISTRO]);
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;

    expect(el.querySelector('tbody dl')).toBeNull();
    el.querySelector<HTMLElement>('tbody tr')!.click();
    fixture.detectChanges();

    const detalle = el.querySelector('tbody dl')!.textContent!;
    expect(detalle).toContain(REGISTRO.usuario!);
    expect(detalle).toContain(REGISTRO.ip);
    expect(detalle).toContain(`${REGISTRO.metodo} ${REGISTRO.ruta}`);
  });
});
