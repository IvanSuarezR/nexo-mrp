import { computed, inject, Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { catchError, map, Observable, of, switchMap, tap } from 'rxjs';
import { environment } from '@env/environment';
import { AppRole, normalizeRole, normalizeRoles } from '@core/permissions/role.model';
import {
  CurrentUser,
  LoginResponse,
  NivelUsuario,
  TemaPreferido,
  UpdateProfileRequest,
} from '@core/auth/auth.models';
import { SessionResetService } from './session-reset.service';
import { getInitials } from '@shared/utils/initials.helper';

export const TOKEN_KEY = 'nexomrp.accessToken';
export const USER_KEY = 'nexomrp.currentUser';

interface BackendUser {
  id: number | string;
  fullName: string;
  email: string;
  roles: string[];
  nombre?: string;
  apellido?: string;
  telefono?: string | null;
  activo?: boolean;
  creadoEn?: string;
  modulos?: string[];
  nivel?: NivelUsuario;
  tema?: TemaPreferido;
}

interface BackendLoginResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string;
  user: BackendUser;
  modulos?: string[];
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly sessionResetService = inject(SessionResetService);
  private readonly baseUrl = `${environment.apiUrl}/api/auth`;

  /**
   * Dónde vive la sesión: localStorage si la persona marcó "Recordarme" (sigue abierta al cerrar el
   * navegador, hasta que vence el token) y sessionStorage si no (se cierra con la pestaña).
   */
  private almacen: Storage = localStorage.getItem(TOKEN_KEY) ? localStorage : sessionStorage;
  private readonly tokenState = signal<string | null>(this.almacen.getItem(TOKEN_KEY));
  private readonly userState = signal<CurrentUser | null>(this.readStoredUser());
  private readonly loadingUserState = signal<boolean>(false);
  private hasLoadedUser = false;

  readonly token = this.tokenState.asReadonly();
  readonly currentUser = this.userState.asReadonly();
  readonly isLoadingUser = this.loadingUserState.asReadonly();
  readonly userRoles = computed<AppRole[]>(() => this.userState()?.roles ?? []);
  readonly currentRole = computed<AppRole | null>(() => {
    const roles = this.userState()?.roles;
    return roles && roles.length > 0 ? roles[0] : null;
  });
  readonly isAuthenticated = computed(() => Boolean(this.tokenState() && this.userState()));

  /** Nivel de la cuenta; las sesiones antiguas sin el campo se deducen de los roles. */
  readonly nivel = computed<NivelUsuario | null>(() => {
    const user = this.userState();
    if (!user) {
      return null;
    }
    if (user.nivel) {
      return user.nivel;
    }
    const roles = user.roles.map(normalizeRole);
    if (roles.includes('SUPER_ADMIN')) {
      return 'SUPER_ADMIN';
    }
    return roles.includes('ADMINISTRADOR') ? 'ADMIN' : 'USUARIO';
  });

  /** El Super Admin administra la plataforma y no trabaja dentro de ninguna empresa. */
  readonly esSuperAdmin = computed(() => this.nivel() === 'SUPER_ADMIN');

  /** Pantalla de inicio según el nivel: consola de plataforma o tablero de la empresa. */
  inicio(): string {
    return this.esSuperAdmin() ? '/saas-admin/tenants' : '/dashboard';
  }
  /** Permisos del claim "permisos" del JWT (fuente de verdad), con respaldo en el usuario almacenado. */
  readonly userPermissions = computed<string[]>(() => {
    const token = this.tokenState();
    const fromToken = token ? this.extractPermissions(token) : null;
    return fromToken ?? this.userState()?.permissions ?? [];
  });
  /** Módulos SaaS contratados por la empresa (del claim "modulos" del JWT o del usuario). */
  readonly userModules = computed<string[]>(() => {
    const token = this.tokenState();
    const fromToken = token ? this.extractModules(token) : null;
    return fromToken ?? this.userState()?.modulos ?? [];
  });

  constructor() {
    // Si ya existe token almacenado al cargar la aplicación, carga los datos del usuario una sola vez
    if (this.tokenState()) {
      this.loadCurrentUserOnce().subscribe({ error: () => undefined });
    }
  }

  /**
   * Consume GET /api/auth/me una sola vez y almacena la respuesta en el estado global reactivo currentUser.
   */
  loadCurrentUserOnce(): Observable<CurrentUser | null> {
    if (this.hasLoadedUser && this.userState()) {
      return of(this.userState());
    }

    const token = this.tokenState();
    if (!token) {
      return of(null);
    }

    this.loadingUserState.set(true);
    return this.http.get<BackendUser>(`${this.baseUrl}/me`).pipe(
      map((user) => {
        const roles = normalizeRoles(user.roles);
        const initials = this.extractInitials(user.fullName);

        const current: CurrentUser = {
          id: String(user.id),
          fullName: user.fullName,
          email: user.email,
          nombre: user.nombre,
          apellido: user.apellido,
          telefono: user.telefono,
          activo: user.activo,
          creadoEn: user.creadoEn,
          roles,
          role: roles[0],
          initials,
          permissions: this.userPermissions(),
          modulos: this.userModules(),
          nivel: user.nivel,
          tema: user.tema ?? 'EMPRESA',
        };
        return current;
      }),
      tap((u) => {
        this.almacen.setItem(USER_KEY, JSON.stringify(u));
        this.userState.set(u);
        this.hasLoadedUser = true;
        this.loadingUserState.set(false);
      }),
      catchError((err) => {
        this.loadingUserState.set(false);
        if (err.status === 401 || err.status === 403) {
          this.clearSession();
        }
        return of(null);
      })
    );
  }

  /**
   * Verifica si el usuario posee un permiso (formato MODULO_ACCION, ej. 'ARTICULOS_CREAR').
   * ADMINISTRADOR siempre tiene acceso. Sin usuario autenticado retorna false.
   */
  hasPermission(permission: string): boolean {
    const user = this.userState();
    if (!user || !permission) {
      return false;
    }
    if (user.roles.map(normalizeRole).includes('ADMINISTRADOR')) {
      return true;
    }
    return this.userPermissions().includes(permission);
  }

  /**
   * Verifica si el plan de suscripción de la empresa incluye el módulo funcional solicitado.
   * Si no hay módulos declarados en el token, permite por defecto (retrocompatibilidad).
   */
  hasModule(moduleName: string): boolean {
    const user = this.userState();
    if (!user || !moduleName) {
      return false;
    }
    const roles = user.roles.map(normalizeRole);
    if (roles.includes('SUPER_ADMIN')) {
      return true;
    }
    const mods = this.userModules();
    if (!mods || mods.length === 0) {
      return true;
    }
    return mods.includes(moduleName);
  }

  /**
   * Verifica si el usuario actual posee al menos uno de los roles solicitados.
   * Si el usuario no tiene roles o no está autenticado, retorna false.
   */
  hasAnyRole(allowedRoles: (AppRole | string)[]): boolean {
    const roles = this.userState()?.roles ?? [];
    if (roles.length === 0 || !allowedRoles || allowedRoles.length === 0) {
      return false;
    }
    const normalizedUserRoles = roles.map(normalizeRole);
    if (normalizedUserRoles.includes('ADMINISTRADOR')) {
      return true;
    }
    return allowedRoles.some((allowed) => normalizedUserRoles.includes(normalizeRole(allowed)));
  }

  hasRole(role: AppRole | string): boolean {
    const expectedRole = normalizeRole(role);
    return this.userRoles().some((userRole) => normalizeRole(userRole) === expectedRole);
  }

  /**
   * Petición real al backend: POST /api/auth/login
   */
  login(email: string, password: string, recordar = false): Observable<LoginResponse> {
    const payload = { email: email.trim(), password };

    return this.http.post<BackendLoginResponse>(`${this.baseUrl}/login`, payload).pipe(
      map((res) => this.toLoginResponse(res)),
      tap((res) => {
        this.almacen = recordar ? localStorage : sessionStorage;
        this.setSession(res);
      })
    );
  }

  /**
   * Renueva el token con los permisos y módulos vigentes (por ejemplo, tras cambiar de plan):
   * POST /api/auth/refresh
   */
  refreshSession(): Observable<LoginResponse> {
    return this.http.post<BackendLoginResponse>(`${this.baseUrl}/refresh`, {}).pipe(
      map((res) => this.toLoginResponse(res)),
      tap((res) => this.setSession(res))
    );
  }

  /**
   * Compara los módulos del plan con los del token y, si cambiaron (un upgrade aprobado más tarde,
   * por ejemplo), renueva la sesión. Devuelve true cuando hubo cambios.
   */
  syncPlanModules(): Observable<boolean> {
    if (!this.tokenState() || this.esSuperAdmin()) {
      return of(false);
    }
    return this.http.get<string[]>(`${environment.apiUrl}/api/saas/mis-modulos`).pipe(
      switchMap((modulos) => {
        const actuales = new Set(this.userModules());
        const iguales = modulos.length === actuales.size && modulos.every((m) => actuales.has(m));
        return iguales ? of(false) : this.refreshSession().pipe(map(() => true));
      }),
      catchError(() => of(false))
    );
  }

  private toLoginResponse(res: BackendLoginResponse): LoginResponse {
    const roles = normalizeRoles(res.user.roles);
    const currentUser: CurrentUser = {
      id: String(res.user.id),
      fullName: res.user.fullName,
      email: res.user.email,
      nombre: res.user.nombre,
      apellido: res.user.apellido,
      telefono: res.user.telefono,
      activo: res.user.activo,
      creadoEn: res.user.creadoEn,
      roles,
      role: roles[0],
      initials: this.extractInitials(res.user.fullName),
      permissions: this.extractPermissions(res.accessToken) ?? [],
      nivel: res.user.nivel,
      tema: res.user.tema ?? 'EMPRESA',
    };
    return {
      accessToken: res.accessToken,
      tokenType: res.tokenType,
      expiresAt: res.expiresAt,
      user: currentUser,
    };
  }

  /**
   * Persiste una sesión recibida externamente (p. ej. tras el registro SaaS).
   * Usa exactamente el mismo mecanismo que login().
   */
  setSession(loginResponse: LoginResponse): void {
    // Una sola copia: la del otro almacenamiento podría ser de una sesión anterior.
    const otro = this.almacen === localStorage ? sessionStorage : localStorage;
    otro.removeItem(TOKEN_KEY);
    otro.removeItem(USER_KEY);
    this.almacen.setItem(TOKEN_KEY, loginResponse.accessToken);
    this.almacen.setItem(USER_KEY, JSON.stringify(loginResponse.user));
    this.tokenState.set(loginResponse.accessToken);
    this.userState.set(loginResponse.user);
    this.hasLoadedUser = true;
  }

  /**
   * Valida la sesión actual: GET /api/auth/me
   */
  refreshCurrentUser(): Observable<CurrentUser> {
    return this.http.get<BackendUser>(`${this.baseUrl}/me`).pipe(
      map((user) => {
        const roles = normalizeRoles(user.roles);
        const initials = this.extractInitials(user.fullName);

        return {
          id: String(user.id),
          fullName: user.fullName,
          email: user.email,
          nombre: user.nombre,
          apellido: user.apellido,
          telefono: user.telefono,
          activo: user.activo,
          creadoEn: user.creadoEn,
          roles,
          role: roles[0],
          initials,
          permissions: this.userPermissions(),
          nivel: user.nivel,
          tema: user.tema ?? 'EMPRESA',
        } as CurrentUser;
      }),
      tap((u) => {
        this.almacen.setItem(USER_KEY, JSON.stringify(u));
        this.userState.set(u);
        this.hasLoadedUser = true;
      })
    );
  }

  updateProfile(request: UpdateProfileRequest): Observable<CurrentUser> {
    return this.http.put<BackendUser>(`${this.baseUrl}/me`, request).pipe(
      map((user) => {
        const roles = normalizeRoles(user.roles);
        return {
          id: String(user.id),
          fullName: user.fullName,
          email: user.email,
          nombre: user.nombre,
          apellido: user.apellido,
          telefono: user.telefono,
          activo: user.activo,
          creadoEn: user.creadoEn,
          roles,
          role: roles[0],
          initials: this.extractInitials(user.fullName),
          permissions: this.userPermissions(),
          nivel: user.nivel,
          tema: user.tema ?? 'EMPRESA',
        };
      }),
      tap((user) => {
        this.almacen.setItem(USER_KEY, JSON.stringify(user));
        this.userState.set(user);
        this.hasLoadedUser = true;
      })
    );
  }

  /** Guarda la apariencia elegida en la cuenta: la usan esta sesión, las próximas y el celular. */
  guardarTema(tema: TemaPreferido): Observable<TemaPreferido> {
    return this.http.put<BackendUser>(`${this.baseUrl}/me/preferencias`, { tema }).pipe(
      map((user) => user.tema ?? tema),
      tap((guardado) => {
        const actual = this.userState();
        if (!actual) return;
        const user = { ...actual, tema: guardado };
        this.almacen.setItem(USER_KEY, JSON.stringify(user));
        this.userState.set(user);
      })
    );
  }

  logout(): void {
    const token = this.tokenState();
    this.clearSession();
    if (token) {
      this.http.post<void>(`${this.baseUrl}/logout`, {}, {
        headers: { Authorization: `Bearer ${token}` },
      }).subscribe({ error: () => undefined });
      return;
    }
  }

  clearSession(): void {
    for (const almacen of [sessionStorage, localStorage]) {
      almacen.removeItem(TOKEN_KEY);
      almacen.removeItem(USER_KEY);
    }
    this.almacen = sessionStorage;
    this.tokenState.set(null);
    this.userState.set(null);
    this.hasLoadedUser = false;
    this.sessionResetService.resetAll();
  }

  private readStoredUser(): CurrentUser | null {
    const value = this.almacen.getItem(USER_KEY);
    if (!value) return null;
    try {
      const parsed = JSON.parse(value) as CurrentUser;
      // Asegurar que roles sea un array válido
      if (!parsed.roles || !Array.isArray(parsed.roles)) {
        parsed.roles = parsed.role ? [parsed.role] : [];
      }
      return parsed;
    } catch {
      this.almacen.removeItem(USER_KEY);
      return null;
    }
  }

  /** Lee el claim "permisos" del payload del JWT; null si el token es inválido o no lo trae. */
  private extractPermissions(token: string): string[] | null {
    try {
      const payload = token.split('.')[1];
      if (!payload) return null;
      const base64 = payload.replace(/-/g, '+').replace(/_/g, '/');
      const bytes = Uint8Array.from(atob(base64), (c) => c.charCodeAt(0));
      const claims = JSON.parse(new TextDecoder().decode(bytes)) as { permisos?: unknown };
      return Array.isArray(claims.permisos)
        ? claims.permisos.filter((p): p is string => typeof p === 'string')
        : null;
    } catch {
      return null;
    }
  }

  /** Lee el claim "modulos" del payload del JWT; null si el token es inválido o no lo trae. */
  private extractModules(token: string): string[] | null {
    try {
      const payload = token.split('.')[1];
      if (!payload) return null;
      const base64 = payload.replace(/-/g, '+').replace(/_/g, '/');
      const bytes = Uint8Array.from(atob(base64), (c) => c.charCodeAt(0));
      const claims = JSON.parse(new TextDecoder().decode(bytes)) as { modulos?: unknown };
      return Array.isArray(claims.modulos)
        ? claims.modulos.filter((m): m is string => typeof m === 'string')
        : null;
    } catch {
      return null;
    }
  }

  extractInitials(fullName?: string | null): string {
    return getInitials(fullName);
  }
}
