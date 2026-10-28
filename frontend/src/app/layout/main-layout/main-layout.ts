import { ChangeDetectionStrategy, Component, inject, OnInit } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { Sidebar } from '../sidebar/sidebar';
import { Navbar } from '../header/navbar';
import { LayoutService } from '../layout.service';
import { TenantThemeService } from '@core/theme/tenant-theme.service';
import { TopMenu } from '../top-menu/top-menu';

@Component({
  selector: 'app-main-layout',
  standalone: true,
  imports: [RouterOutlet, Sidebar, Navbar, TopMenu, TranslatePipe],
  templateUrl: './main-layout.html',
  styleUrl: './main-layout.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MainLayout implements OnInit {
  protected readonly layout = inject(LayoutService);
  protected readonly theme = inject(TenantThemeService);

  ngOnInit(): void {
    this.theme.loadAuthenticated().subscribe((config) => {
      this.layout.setCollapsed(config.menuColapsado);
    });
  }

  protected retryThemeLoad(): void {
    this.theme.retryLoad().subscribe((config) => this.layout.setCollapsed(config.menuColapsado));
  }
}
