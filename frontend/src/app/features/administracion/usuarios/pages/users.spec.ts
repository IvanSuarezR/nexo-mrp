import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { ConfirmationService, MessageService } from 'primeng/api';
import { AuthService } from '@core/auth/auth.service';
import { UsuarioResponse } from '@shared/models/usuario.model';
import { RolResponse } from '../models/rol.model';
import { RolesService } from '../services/roles.service';
import { UsuariosService } from '../services/usuarios.service';
import { Users } from './users';

describe('Users Component', () => {
  let component: Users;
  let fixture: ComponentFixture<Users>;
  let usuariosService: any;
  let rolesService: any;
  let confirmationService: ConfirmationService;
  let messageService: MessageService;
  let authService: any;

  const mockUsers: UsuarioResponse[] = [
    {
      id: 1,
      nombre: 'Administrador',
      apellido: 'Sistema',
      email: 'admin@nexo.local',
      telefono: '70011223',
      activo: true,
      roles: ['ADMINISTRADOR'],
      almacenIds: [],
      creadoEn: '2026-10-01T10:00:00Z',
    },
    {
      id: 2,
      nombre: 'Carlos',
      apellido: 'Planificador',
      email: 'carlos@nexo.local',
      telefono: '78899001',
      activo: true,
      roles: ['PLANIFICADOR'],
      almacenIds: [],
      creadoEn: '2026-10-02T11:00:00Z',
    },
    {
      id: 3,
      nombre: 'Maria',
      apellido: 'Inactiva',
      email: 'maria@nexo.local',
      telefono: null,
      activo: false,
      roles: ['COMPRADOR'],
      almacenIds: [],
      creadoEn: '2026-10-03T12:00:00Z',
    },
  ];

  const mockRoles: RolResponse[] = [
    { id: 1, nombre: 'ADMINISTRADOR', permisos: [] },
    { id: 2, nombre: 'PLANIFICADOR', permisos: [] },
    { id: 3, nombre: 'COMPRADOR', permisos: [] },
    { id: 4, nombre: 'ALMACENERO', permisos: [] },
  ];

  beforeEach(async () => {
    usuariosService = {
      getUsuarios: vi.fn().mockReturnValue(of(mockUsers)),
      getUsuarioById: vi.fn().mockReturnValue(of(mockUsers[0])),
      getAlmacenes: vi.fn().mockReturnValue(of([{ id: 7, nombre: 'Central', activo: true }])),
      createUsuario: vi.fn().mockReturnValue(
        of({
          id: 4,
          nombre: 'Nuevo',
          apellido: 'Usuario',
          email: 'nuevo@nexo.local',
          telefono: null,
          activo: true,
          roles: ['PLANIFICADOR'],
          creadoEn: '2026-10-08T12:00:00Z',
        }),
      ),
      updateUsuario: vi.fn().mockReturnValue(
        of({
          ...mockUsers[1],
          nombre: 'Carlos Modificado',
        }),
      ),
      disableUsuario: vi.fn().mockReturnValue(of(void 0)),
      getSuscripcion: vi.fn().mockReturnValue(
        of({
          plan: { id: 1, nombre: 'BASICO', maxUsuarios: 3 },
          estado: 'ACTIVA',
          usuarios: { usados: 3, limite: 3, ilimitado: false },
        }),
      ),
    };

    rolesService = {
      getRoles: vi.fn().mockReturnValue(of(mockRoles)),
    };

    authService = {
      currentUser: vi.fn().mockReturnValue({ id: '1', email: 'admin@nexo.local' }),
      hasRole: vi.fn().mockReturnValue(true),
      hasPermission: vi.fn().mockReturnValue(true),
    };

    await TestBed.configureTestingModule({
      imports: [Users],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        ConfirmationService,
        MessageService,
        { provide: UsuariosService, useValue: usuariosService },
        { provide: RolesService, useValue: rolesService },
        { provide: AuthService, useValue: authService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Users);
    component = fixture.componentInstance;
    confirmationService = TestBed.inject(ConfirmationService);
    messageService = TestBed.inject(MessageService);
    fixture.detectChanges();
  });

  it('debe crearse y cargar la lista de usuarios y roles', () => {
    expect(component).toBeTruthy();
    expect(component.usuarios().length).toBe(3);
    expect(component.roles().length).toBe(4);
    expect(component.loading()).toBe(false);
  });

  it('debe filtrar correctamente por texto de búsqueda', () => {
    component.setSearch('carlos');
    expect(component.filtrados().length).toBe(1);
    expect(component.filtrados()[0].nombre).toBe('Carlos');

    component.setSearch('70011223');
    expect(component.filtrados().length).toBe(1);
    expect(component.filtrados()[0].id).toBe(1);

    component.setSearch('');
    expect(component.filtrados().length).toBe(3);
  });

  it('debe filtrar correctamente por rol y por estado', () => {
    component.setRoleFilter('PLANIFICADOR');
    expect(component.filtrados().length).toBe(1);
    expect(component.filtrados()[0].email).toBe('carlos@nexo.local');

    component.setRoleFilter('');
    component.setStatusFilter('INACTIVOS');
    expect(component.filtrados().length).toBe(1);
    expect(component.filtrados()[0].activo).toBe(false);

    component.setStatusFilter('ACTIVOS');
    expect(component.filtrados().length).toBe(2);
  });

  it('debe abrir y cerrar el modal flotante de detalle de usuario (5b)', () => {
    const user = mockUsers[1];
    component.verDetalle(user);
    expect(component.showDetalleModal()).toBe(true);
    expect(component.selected()).toEqual(user);

    component.cerrarDetalleModal();
    expect(component.showDetalleModal()).toBe(false);
  });

  it('debe abrir modal de edición desde el detalle', () => {
    const user = mockUsers[1];
    component.verDetalle(user);
    component.editarDesdeDetalle(user);

    expect(component.showDetalleModal()).toBe(false);
    expect(component.showModal()).toBe(true);
    expect(component.isEditing()).toBe(true);
    expect(component.editingId()).toBe(user.id);
    expect(component.formNombre).toBe('Carlos');
  });

  it('debe mostrar y guardar los almacenes seleccionados para ALMACENERO', () => {
    const user: UsuarioResponse = {
      ...mockUsers[1],
      roles: ['ALMACENERO'],
      almacenIds: [7],
    };
    component.abrirEditar(user);

    expect(component.esAlmaceneroSeleccionado()).toBe(true);
    expect(component.almacenes()).toEqual([{ id: 7, nombre: 'Central', activo: true }]);
    expect(component.isAlmacenSelected(7)).toBe(true);

    component.formNombre = 'Carlos';
    component.formApellido = 'Planificador';
    component.toggleAlmacen(7);
    component.guardar();

    expect(usuariosService.updateUsuario).toHaveBeenCalledWith(
      user.id,
      expect.objectContaining({ almacenIds: [] }),
    );
  });

  it('debe validar formulario antes de crear un usuario', () => {
    const toastSpy = vi.spyOn(messageService, 'add');
    component.abrirCrear();
    component.formNombre = '';
    component.guardar();

    expect(toastSpy).toHaveBeenCalledWith(
      expect.objectContaining({ severity: 'warn', summary: 'Revisa el formulario' }),
    );
    expect(usuariosService.createUsuario).not.toHaveBeenCalled();
  });

  it('debe impedir que el usuario autenticado desactive su propia cuenta', () => {
    const toastSpy = vi.spyOn(messageService, 'add');
    const selfUser = mockUsers[0]; // id 1, admin@nexo.local
    component.desactivar(selfUser);

    expect(toastSpy).toHaveBeenCalledWith(
      expect.objectContaining({
        severity: 'warn',
        summary: 'Acción no permitida',
      }),
    );
  });

  it('debe confirmar y desactivar un usuario cuando no es sí mismo', () => {
    const confirmSpy = vi.spyOn(confirmationService, 'confirm').mockImplementation((opts: any) => {
      opts.accept();
      return confirmationService;
    });

    const targetUser = mockUsers[1]; // Carlos
    component.desactivar(targetUser);

    expect(confirmSpy).toHaveBeenCalled();
    expect(usuariosService.disableUsuario).toHaveBeenCalledWith(targetUser.id);
  });

  it('debe confirmar y activar un usuario inactivo usando updateUsuario con activo=true', () => {
    const confirmSpy = vi.spyOn(confirmationService, 'confirm').mockImplementation((opts: any) => {
      opts.accept();
      return confirmationService;
    });

    const inactiveUser = mockUsers[2]; // Maria (inactiva)
    component.activar(inactiveUser);

    expect(confirmSpy).toHaveBeenCalled();
    expect(usuariosService.updateUsuario).toHaveBeenCalledWith(
      inactiveUser.id,
      expect.objectContaining({ activo: true }),
    );
  });

  it('debe calcular correctamente limiteAlcanzado y porcentajeUso del plan', () => {
    expect(component.limiteAlcanzado()).toBe(true);
    expect(component.porcentajeUso()).toBe(100);

    const toastSpy = vi.spyOn(messageService, 'add');
    component.abrirCrear();

    expect(toastSpy).toHaveBeenCalledWith(
      expect.objectContaining({
        severity: 'warn',
        summary: 'Límite de usuarios alcanzado',
      }),
    );
    expect(component.showModal()).toBe(false);
  });
});
