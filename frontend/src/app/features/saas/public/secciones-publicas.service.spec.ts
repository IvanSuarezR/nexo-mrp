import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { SeccionesPublicas } from './secciones-publicas.service';

describe('SeccionesPublicas', () => {
  let router: { url: string; navigate: ReturnType<typeof vi.fn> };
  let contenedor: HTMLElement;
  let planes: HTMLElement;

  beforeEach(() => {
    router = { url: '/', navigate: vi.fn() };
    contenedor = document.createElement('div');
    contenedor.setAttribute('data-desplazamiento-publico', '');
    contenedor.scrollTo = vi.fn() as unknown as HTMLElement['scrollTo'];
    planes = document.createElement('section');
    planes.id = 'planes';
    planes.scrollIntoView = vi.fn();
    contenedor.appendChild(planes);
    document.body.appendChild(contenedor);
    TestBed.configureTestingModule({ providers: [{ provide: Router, useValue: router }] });
  });

  afterEach(() => contenedor.remove());

  it('en la página de inicio desplaza hasta la sección y la marca como activa', () => {
    const secciones = TestBed.inject(SeccionesPublicas);
    secciones.ir('planes');

    expect(planes.scrollIntoView).toHaveBeenCalledWith({ behavior: 'smooth', block: 'start' });
    expect(secciones.activa()).toBe('planes');
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('"Inicio" vuelve al principio de la página', () => {
    const secciones = TestBed.inject(SeccionesPublicas);
    secciones.ir('inicio');

    expect(contenedor.scrollTo).toHaveBeenCalledWith({ top: 0, behavior: 'smooth' });
    expect(secciones.activa()).toBe('inicio');
  });

  it('fuera de la página de inicio no marca ninguna sección', () => {
    const secciones = TestBed.inject(SeccionesPublicas);
    expect(secciones.activa()).toBeNull();

    secciones.observar();
    secciones.dejarDeObservar();
    expect(secciones.activa()).toBeNull();
  });

  it('desde otra página pública navega al inicio con la sección como fragmento', () => {
    router.url = '/registro-empresa';
    TestBed.inject(SeccionesPublicas).ir('planes');

    expect(router.navigate).toHaveBeenCalledWith(['/'], { fragment: 'planes' });
    expect(planes.scrollIntoView).not.toHaveBeenCalled();
  });
});
