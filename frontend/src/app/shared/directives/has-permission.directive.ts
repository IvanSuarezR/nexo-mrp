import { Directive, Input, TemplateRef, ViewContainerRef, inject, effect } from '@angular/core';
import { AuthService } from '../../core/auth/auth.service';

/**
 * Directiva estructural de permisos granulares (claim "permisos" del JWT).
 * ADMINISTRADOR siempre tiene acceso.
 *
 * Uso:
 *   <button *appHasPermission="'ARTICULOS_CREAR'">Nuevo</button>
 */
@Directive({
  selector: '[appHasPermission]',
  standalone: true,
})
export class HasPermissionDirective {
  private readonly auth = inject(AuthService);
  private readonly templateRef = inject(TemplateRef<unknown>);
  private readonly viewContainer = inject(ViewContainerRef);

  private permission = '';

  constructor() {
    effect(() => {
      this.auth.currentUser();
      this.auth.userPermissions();
      this.updateView();
    });
  }

  @Input() set appHasPermission(permission: string) {
    this.permission = permission || '';
    this.updateView();
  }

  private updateView(): void {
    if (this.auth.hasPermission(this.permission)) {
      if (this.viewContainer.length === 0) {
        this.viewContainer.createEmbeddedView(this.templateRef);
      }
    } else {
      this.viewContainer.clear();
    }
  }
}
