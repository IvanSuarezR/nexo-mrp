import { Directive, Input, TemplateRef, ViewContainerRef, inject, effect } from '@angular/core';
import { AppRole, normalizeRole } from '../../core/permissions/role.model';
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

  private allowedRoles: (AppRole | string)[] = [];

  constructor() {
    effect(() => {
      // Reacciona reactivamente a cada cambio en la lista de roles del usuario
      this.auth.userRoles();
      this.updateView();
    });
  }

  @Input() set appHasRole(roles: (AppRole | string)[]) {
    this.allowedRoles = roles || [];
    this.updateView();
  }

  private updateView(): void {
    const hasAccess = this.auth.hasAnyRole(this.allowedRoles);

    if (hasAccess) {
      if (this.viewContainer.length === 0) {
        this.viewContainer.createEmbeddedView(this.templateRef);
      }
    } else {
      this.viewContainer.clear();
    }
  }
}

