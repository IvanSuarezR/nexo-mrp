import { Directive, Input, TemplateRef, ViewContainerRef, inject, effect } from '@angular/core';
import { AppRole, normalizeRole } from '../../core/models/role.model';
import { AuthService } from '../../core/auth/auth.service';

/**
 * Directiva estructural de RBAC.
 * Muestra/oculta el elemento según el rol activo del usuario.
 *
 * Uso:
 *   <div *appHasRole="['ADMINISTRADOR', 'PLANIFICADOR']">contenido restringido</div>
 */
@Directive({
  selector: '[appHasRole]',
  standalone: true,
})
export class HasRoleDirective {
  private readonly auth = inject(AuthService);
  private readonly templateRef = inject(TemplateRef<unknown>);
  private readonly viewContainer = inject(ViewContainerRef);

  private allowedRoles: AppRole[] = [];

  constructor() {
    // Reacciona reactivamente a cada cambio de rol
    effect(() => {
      const currentRole = this.auth.currentRole();
      this.updateView(currentRole);
    });
  }

  @Input() set appHasRole(roles: AppRole[]) {
    this.allowedRoles = roles;
    this.updateView(this.auth.currentRole());
  }

  private updateView(role: AppRole): void {
    const currentNorm = normalizeRole(role);
    const hasAccess = this.allowedRoles.some((r) => normalizeRole(r) === currentNorm);

    if (hasAccess) {
      if (this.viewContainer.length === 0) {
        this.viewContainer.createEmbeddedView(this.templateRef);
      }
    } else {
      this.viewContainer.clear();
    }
  }
}

