import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { MessageService } from 'primeng/api';
import { describe, expect, it } from 'vitest';
import { ArticuloResponse } from '@shared/models/articulo.models';
import { ArticuloFormDialog } from './articulo-form-dialog';

const KIT = {
  id: 7,
  codigo: 'SE-KIT-001',
  descripcion: 'Kit de herrajes',
  tipo: 'SUBENSAMBLE',
  origen: 'FANTASMA',
  idUnidad: 1,
  leadTime: 0,
  consumoAnual: 0,
  activo: true,
} as unknown as ArticuloResponse;

describe('ArticuloFormDialog', () => {
  it('editar un kit conserva su origen: al pasarlo a Fabricado el MRP volvía a planificarlo', () => {
    TestBed.configureTestingModule({
      imports: [ArticuloFormDialog],
      providers: [provideHttpClient(), MessageService],
    });
    const fixture = TestBed.createComponent(ArticuloFormDialog);
    fixture.componentRef.setInput('articulo', KIT);
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();

    const dialogo = fixture.componentInstance;
    expect(dialogo.form.controls.origen.value).toBe('FANTASMA');
    expect(dialogo.origenOpciones.map((o) => o.value)).toContain('FANTASMA');
  });
});
