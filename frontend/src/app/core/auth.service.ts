import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { tap } from 'rxjs';
import { CurrentUser, LoginResponse } from './auth.models';

const TOKEN_KEY = 'nexomrp.accessToken';
const USER_KEY = 'nexomrp.currentUser';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly tokenState = signal<string | null>(sessionStorage.getItem(TOKEN_KEY));
  private readonly userState = signal<CurrentUser | null>(this.readStoredUser());

  readonly token = this.tokenState.asReadonly();
  readonly currentUser = this.userState.asReadonly();
  readonly isAuthenticated = computed(() => Boolean(this.tokenState()));

  login(email: string, password: string) {
    return this.http.post<LoginResponse>('/api/auth/login', { email, password }).pipe(
      tap((response) => {
        sessionStorage.setItem(TOKEN_KEY, response.accessToken);
        sessionStorage.setItem(USER_KEY, JSON.stringify(response.user));
        this.tokenState.set(response.accessToken);
        this.userState.set(response.user);
      }),
    );
  }

  refreshCurrentUser() {
    return this.http.get<CurrentUser>('/api/auth/me').pipe(
      tap((user) => {
        sessionStorage.setItem(USER_KEY, JSON.stringify(user));
        this.userState.set(user);
      }),
    );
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
