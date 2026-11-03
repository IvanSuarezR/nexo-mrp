import { provideRouter } from '@angular/router';
import { TestBed } from '@angular/core/testing';
import { MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { RolesService } from '../services/roles.service';
import { UsuariosService } from '../services/usuarios.service';
import { RolesPermisos } from './roles-permisos';

const ROLES = [
  { id: 1, nombre: 'ADMINISTRADOR', permisos: [] },
  { id: 8, nombre: 'AUDITOR_INTERNO', permisos: [] },
  { id: 9, nombre: 'IMAGEN_Y_MARCA', permisos: [] },
];

function crear(servicioRoles: Record<string, unknown>) {
  TestBed.configureTestingModule({
    imports: [RolesPermisos],
    providers: [
      provideRouter([]),
      MessageService,
      {
        provide: RolesService,
        useValue: { getRoles: vi.fn().mockReturnValue(of(ROLES)), getPermissions: vi.fn().mockReturnValue(of([])), ...servicioRoles },
      },
      {
        provide: UsuariosService,
        useValue: { getUsuarios: vi.fn().mockReturnValue(of([{ id: 3, roles: ['AUDITOR_INTERNO'] }])) },
      },
    ],
  });
  const fixture = TestBed.createComponent(RolesPermisos);
  fixture.detectChanges();
  return fixture;
}

describe('RolesPermisos', () => {
  it('un rol propio sin usuarios se elimina tras confirmar con su nombre', () => {
    const deleteRole = vi.fn().mockReturnValue(of(undefined));
    const fixture = crear({ deleteRole });
    const pagina = fixture.componentInstance;
    const item = pagina.tableItems().find((i) => i.nombre === 'IMAGEN_Y_MARCA')!;

    pagina.rolAEliminar.set(item.id);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="confirmar-eliminar-rol"]').textContent).toContain('¿Eliminar');

    pagina.eliminarRol(item);
    expect(deleteRole).toHaveBeenCalledWith(9);
    expect(pagina.tableItems().map((i) => i.nombre)).not.toContain('IMAGEN_Y_MARCA');
    expect(pagina.rolAEliminar()).toBeNull();
  });

  it('si el servidor lo rechaza, el rol sigue y se muestra el motivo', () => {
    const deleteRole = vi.fn().mockReturnValue(throwError(() => ({ error: { message: 'El rol sigue asignado.' } })));
    const fixture = crear({ deleteRole });
    const pagina = fixture.componentInstance;
    const item = pagina.tableItems().find((i) => i.nombre === 'IMAGEN_Y_MARCA')!;

    pagina.eliminarRol(item);

    expect(pagina.tableItems().map((i) => i.nombre)).toContain('IMAGEN_Y_MARCA');
    expect(pagina.errorMessage()).toContain('sigue asignado');
  });

  it('los roles del sistema no ofrecen eliminar, y uno con usuarios queda inhabilitado', () => {
    const fixture = crear({});
    const botones = [...fixture.nativeElement.querySelectorAll('button[aria-label^="Eliminar rol"]')] as HTMLButtonElement[];
    const nombres = botones.map((b) => b.getAttribute('aria-label'));
    expect(nombres.some((n) => n?.includes('Administrador'))).toBe(false);
    expect(botones.length).toBeGreaterThan(0);
    expect(botones.find((b) => b.getAttribute('aria-label')?.toLowerCase().includes('auditor'))?.disabled).toBe(true);
  });
});
