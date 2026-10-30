import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { ApiError } from '@core/auth/auth.models';
import { AuthService } from '@core/auth/auth.service';
import { TenantThemeService } from '@core/theme/tenant-theme.service';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, TranslatePipe],
  templateUrl: './login.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Login implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly theme = inject(TenantThemeService);
  private readonly translations = inject(TranslateService);
  private readonly router = inject(Router);

  protected readonly loading = signal(false);
  protected readonly error = signal('');
  protected readonly showPassword = signal(false);
  protected readonly year = new Date().getFullYear();

  protected readonly form = new FormGroup({
    email: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.email],
    }),
    password: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.minLength(8)],
    }),
    rememberMe: new FormControl(true, {
      nonNullable: true,
    }),
  });

  readonly logoSrc = this.theme.logoSrc;
  readonly loadError = this.theme.loadError;

  protected readonly puntos = [
    { icono: 'pi-calendar', texto: 'Planificación MRP' },
    { icono: 'pi-box', texto: 'Inventario al día' },
    { icono: 'pi-sitemap', texto: 'Listas de materiales' },
    { icono: 'pi-mobile', texto: 'App con escáner' },
  ];

  /** Los errores de un campo se muestran al salir de él o al intentar ingresar, no mientras se escribe. */
  protected mostrarError(campo: 'email' | 'password'): boolean {
    const control = this.form.controls[campo];
    return control.invalid && control.touched;
  }

  ngOnInit(): void {
    this.theme.loadPublic().subscribe();
  }

  protected retryThemeLoad(): void {
    this.theme.retryLoad().subscribe();
  }

  protected togglePassword(): void {
    this.showPassword.update((val) => !val);
  }

  protected submit(): void {
    if (this.form.invalid || this.loading()) {
      this.form.markAllAsTouched();
      return;
    }
    this.loading.set(true);
    this.error.set('');
    const { email, password } = this.form.getRawValue();
    this.auth
      .login(email, password)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: () => {
          this.theme.loadAuthenticated().subscribe(() => void this.router.navigateByUrl(this.auth.inicio()));
        },
        error: (err: HttpErrorResponse) => {
          const apiError = err.error as ApiError | undefined;
          this.error.set(
            apiError?.message ||
              (err.status === 401
                ? String(this.translations.instant('LOGIN.invalidCredentials'))
                : String(this.translations.instant('LOGIN.error'))),
          );
        },
      });
  }
}

