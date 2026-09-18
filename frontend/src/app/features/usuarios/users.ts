import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';
import { ApiError, CreateUserRequest, UserAccount, UserRole } from '../../core/auth/auth.models';

@Component({
  selector: 'app-users',
  imports: [ReactiveFormsModule],
  templateUrl: './users.html',
  styleUrl: './users.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Users {
  private readonly http = inject(HttpClient);
  protected readonly users = signal<UserAccount[]>([]);
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly error = signal('');

  /** Los 6 roles exactos del sistema */
  protected readonly roles: UserRole[] = [
    'ADMINISTRADOR',
    'PLANIFICADOR',
    'COMPRADOR',
    'ALMACENERO',
    'JEFE_PRODUCCION',
    'OPERADOR_DE_PLANTA',
  ];

  protected readonly form = new FormGroup({
    fullName: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    email: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.email],
    }),
    password: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.minLength(8)],
    }),
    role: new FormControl<UserRole>('PLANIFICADOR', {
      nonNullable: true,
      validators: [Validators.required],
    }),
  });

  constructor() {
    this.load();
  }

  protected create(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.error.set('');
    const request: CreateUserRequest = this.form.getRawValue();
    this.http
      .post<UserAccount>('/api/users', request)
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (created) => {
          this.users.update((current) =>
            [...current, created].sort((a, b) => a.fullName.localeCompare(b.fullName)),
          );
          this.form.reset({ fullName: '', email: '', password: '', role: 'PLANIFICADOR' });
        },
        error: (response: HttpErrorResponse) => this.showError(response),
      });
  }

  private load(): void {
    this.http
      .get<UserAccount[]>('/api/users')
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (users) => this.users.set(users),
        error: (response: HttpErrorResponse) => this.showError(response),
      });
  }

  private showError(response: HttpErrorResponse): void {
    const apiError = response.error as ApiError | undefined;
    this.error.set(apiError?.message || 'No fue posible completar la operación');
  }
}
