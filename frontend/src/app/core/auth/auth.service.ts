import { computed, Injectable, signal } from '@angular/core';
import { delay, Observable, of, tap, throwError } from 'rxjs';
import { AppRole } from '../models/role.model';
import { CurrentUser, LoginResponse } from './auth.models';

const TOKEN_KEY = 'nexomrp.accessToken';
const USER_KEY = 'nexomrp.currentUser';

/** Usuarios mock para desarrollo/demo — cubre los 6 roles del sistema */
export const MOCK_USERS: Record<AppRole, CurrentUser> = {
  ADMINISTRADOR: {
    id: '1',
    fullName: 'Eva Huarachi',
    email: 'admin@nexomrp.local',
    role: 'ADMINISTRADOR',
    initials: 'EH',
  },
  PLANIFICADOR: {
    id: '2',
    fullName: 'Carlos Ramos',
    email: 'planificador@nexomrp.local',
    role: 'PLANIFICADOR',
    initials: 'CR',
  },
  JEFE_PRODUCCION: {
    id: '3',
    fullName: 'Marcos Vaca',
    email: 'jefe.prod@nexomrp.local',
    role: 'JEFE_PRODUCCION',
    initials: 'MV',
  },
  JEFE_DE_PRODUCCION: {
    id: '3',
    fullName: 'Marcos Vaca',
    email: 'jefe.prod@nexomrp.local',
    role: 'JEFE_DE_PRODUCCION',
    initials: 'MV',
  },
  ALMACENERO: {
    id: '4',
    fullName: 'Lucia Flores',
    email: 'almacen@nexomrp.local',
    role: 'ALMACENERO',
    initials: 'LF',
  },
  COMPRADOR: {
    id: '5',
    fullName: 'Jorge Justiniano',
    email: 'compras@nexomrp.local',
    role: 'COMPRADOR',
    initials: 'JJ',
  },
  OPERADOR_DE_PLANTA: {
    id: '6',
    fullName: 'Pedro Quispe',
    email: 'operario@nexomrp.local',
    role: 'OPERADOR_DE_PLANTA',
    initials: 'PQ',
  },
  OPERADOR_PLANTA: {
    id: '6',
    fullName: 'Pedro Quispe',
    email: 'operario@nexomrp.local',
    role: 'OPERADOR_PLANTA',
    initials: 'PQ',
  },
};

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly tokenState = signal<string | null>(sessionStorage.getItem(TOKEN_KEY));
  private readonly userState = signal<CurrentUser | null>(this.readStoredUser());

  readonly token = this.tokenState.asReadonly();
  readonly currentUser = this.userState.asReadonly();
  readonly currentRole = computed<AppRole>(() => this.userState()?.role ?? 'ADMINISTRADOR');
  readonly isAuthenticated = computed(() => Boolean(this.tokenState() || this.userState()));

  /**
   * Autenticación local simulada sin backend.
   * Valida credenciales contra MOCK_USERS con contraseña mínima de 6 caracteres.
   */
  login(email: string, password: string): Observable<LoginResponse> {
    const cleanEmail = email.trim().toLowerCase();
    const matchedRole = (Object.keys(MOCK_USERS) as AppRole[]).find(
      (role) => MOCK_USERS[role].email.toLowerCase() === cleanEmail,
    );

    if (matchedRole && password && password.length >= 6) {
      const user = MOCK_USERS[matchedRole];
      const token = `mock-token-${user.role.toLowerCase()}-${Date.now()}`;
      const response: LoginResponse = {
        accessToken: token,
        tokenType: 'Bearer',
        expiresAt: new Date(Date.now() + 86400000).toISOString(),
        user,
      };

      return of(response).pipe(
        delay(300),
        tap((res) => {
          sessionStorage.setItem(TOKEN_KEY, res.accessToken);
          sessionStorage.setItem(USER_KEY, JSON.stringify(res.user));
          this.tokenState.set(res.accessToken);
          this.userState.set(res.user);
        }),
      );
    }

    return throwError(
      () =>
        new Error(
          'Credenciales inválidas. Usa uno de los correos autorizados y contraseña de al menos 6 caracteres (ej. 123456).',
        ),
    ).pipe(delay(300));
  }

  /**
   * Refresco local simulado del usuario en sesión.
   */
  refreshCurrentUser(): Observable<CurrentUser> {
    const user = this.userState() ?? MOCK_USERS['ADMINISTRADOR'];
    return of(user).pipe(
      delay(100),
      tap((u) => {
        sessionStorage.setItem(USER_KEY, JSON.stringify(u));
        this.userState.set(u);
      }),
    );
  }

  /**
   * Cambia el rol activo (modo demo/desarrollo).
   * Simula un usuario diferente sin llamada al backend.
   */
  switchRole(role: AppRole): void {
    const mockUser = MOCK_USERS[role];
    const token = `mock-token-${mockUser.role.toLowerCase()}-${Date.now()}`;
    sessionStorage.setItem(TOKEN_KEY, token);
    sessionStorage.setItem(USER_KEY, JSON.stringify(mockUser));
    this.tokenState.set(token);
    this.userState.set(mockUser);
  }

  logout(): void {
    sessionStorage.removeItem(TOKEN_KEY);
    sessionStorage.removeItem(USER_KEY);
    this.tokenState.set(null);
    this.userState.set(null);
  }

  private readStoredUser(): CurrentUser | null {
    const value = sessionStorage.getItem(USER_KEY);
    if (!value) return null;
    try {
      return JSON.parse(value) as CurrentUser;
    } catch {
      sessionStorage.removeItem(USER_KEY);
      return null;
    }
  }
}

