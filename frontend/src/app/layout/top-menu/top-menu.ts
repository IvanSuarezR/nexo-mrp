import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthService } from '@core/auth/auth.service';
import { TenantThemeService } from '@core/theme/tenant-theme.service';
import { SIDEBAR_MENU, isNavItemVisible } from '../sidebar/sidebar-menu.config';

@Component({
  selector: 'app-top-menu',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, TranslatePipe],
  template: `
    <header class="flex min-h-14 items-center gap-4 border-b border-line bg-card px-4">
      <img [src]="theme.logoSrc() || '/logo-nexo2.png'" alt="" class="h-8 w-8 object-contain" />
      <nav [attr.aria-label]="'NAVBAR.mainNavigation' | translate" class="flex min-w-0 flex-1 items-center gap-1 overflow-x-auto">
        @for (group of menu(); track group.title) {
          @for (item of group.items; track item.route) {
            <a [routerLink]="item.route" routerLinkActive="!bg-brand !text-[var(--tenant-primary-contrast)]"
              [routerLinkActiveOptions]="{ exact: item.exactMatch ?? false }"
              class="whitespace-nowrap rounded px-3 py-2 text-xs font-semibold text-ink hover:bg-app-bg">
              {{ ('MENU.' + item.label) | translate }}
            </a>
          }
        }
      </nav>
    </header>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class TopMenu {
  protected readonly auth = inject(AuthService);
  protected readonly theme = inject(TenantThemeService);

  protected readonly menu = computed(() => {
    const roles = this.auth.userRoles();
    const preferences = this.theme.config().itemsMenu;
    this.auth.userPermissions();
    return SIDEBAR_MENU.map((group) => ({
      ...group,
      items: group.items
        .filter((item) => isNavItemVisible(item, roles, (permission) => this.auth.hasPermission(permission)))
        .filter((item) => preferences[item.route]?.visible !== false)
        .sort((left, right) =>
          (preferences[left.route]?.orden ?? Number.MAX_SAFE_INTEGER)
          - (preferences[right.route]?.orden ?? Number.MAX_SAFE_INTEGER),
        ),
    })).filter((group) => group.items.length > 0);
  });
}