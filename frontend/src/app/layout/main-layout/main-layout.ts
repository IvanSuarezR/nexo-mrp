import { DOCUMENT } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  effect,
  inject,
  OnInit,
  untracked,
} from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { Sidebar } from '../sidebar/sidebar';
import { Navbar } from '../header/navbar';
import { LayoutService } from '../layout.service';
import { TenantThemeService } from '@core/theme/tenant-theme.service';
import { TopMenu } from '../top-menu/top-menu';
import { AuthService } from '@core/auth/auth.service';
import { AsistenteAyuda } from '../asistente/asistente-ayuda';

@Component({
  selector: 'app-main-layout',
  standalone: true,
  imports: [RouterOutlet, Sidebar, Navbar, TopMenu, TranslatePipe, AsistenteAyuda],
  templateUrl: './main-layout.html',
  styleUrl: './main-layout.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MainLayout implements OnInit {
  protected readonly layout = inject(LayoutService);
  protected readonly theme = inject(TenantThemeService);
  private readonly auth = inject(AuthService);
  private readonly document = inject(DOCUMENT);
  private readonly destroyRef = inject(DestroyRef);
  private ultimaRevisionPlan = 0;

  constructor() {
    // La apariencia elegida por la persona (guardada en su cuenta) manda sobre la de la empresa.
    effect(() => {
      const tema = this.auth.currentUser()?.tema;
      if (tema) {
        untracked(() => this.theme.establecerTema(tema));
      }
    });
  }

  ngOnInit(): void {
    this.theme.loadAuthenticated().subscribe((config) => {
      this.layout.setCollapsed(config.menuColapsado);
    });
    // Un cambio de plan aprobado mientras la sesión estaba abierta trae módulos nuevos: se revisa al
    // entrar y cada vez que el usuario vuelve a la pestaña (como mucho una vez por minuto).
    this.revisarPlan();
    const alVolver = () => {
      if (this.document.visibilityState === 'visible') {
        this.revisarPlan();
      }
    };
    this.document.addEventListener('visibilitychange', alVolver);
    this.destroyRef.onDestroy(() => this.document.removeEventListener('visibilitychange', alVolver));
  }

  private revisarPlan(): void {
    const ahora = Date.now();
    if (ahora - this.ultimaRevisionPlan < 60_000) {
      return;
    }
    this.ultimaRevisionPlan = ahora;
    this.auth.syncPlanModules().subscribe();
  }

  protected retryThemeLoad(): void {
    this.theme.retryLoad().subscribe((config) => this.layout.setCollapsed(config.menuColapsado));
  }
}
