import {
  ChangeDetectionStrategy,
  Component,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { DatePipe, DecimalPipe, CommonModule } from '@angular/common';

import { ButtonModule } from 'primeng/button';
import { ProgressSpinner } from 'primeng/progressspinner';

import { SaasApiService } from '../../data/saas-api.service';
import { SaasStore } from '../../data/saas.store';
import { ConsumoRecursoDto, MiSuscripcionResponse } from '../../data/saas.models';
import { UpgradePlanDialog } from './upgrade-plan-dialog';

@Component({
  selector: 'app-suscripcion',
  standalone: true,
  imports: [
    CommonModule,
    DecimalPipe,
    DatePipe,
    ButtonModule,
    ProgressSpinner,
    UpgradePlanDialog,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './suscripcion.html',
})
export class SuscripcionPage implements OnInit {
  private readonly api = inject(SaasApiService);
  private readonly store = inject(SaasStore);

  readonly loading = signal(false);
  readonly errorMsg = signal<string | null>(null);
  readonly upgradeVisible = signal(false);
  readonly datos = this.store.suscripcion;

  ngOnInit(): void {
    if (!this.store.suscripcion()) {
      this.cargar();
    }
  }

  cargar(): void {
    this.loading.set(true);
    this.errorMsg.set(null);
    this.api.getMiSuscripcion().subscribe({
      next: (data) => {
        this.store.setSuscripcion(data);
        this.loading.set(false);
      },
      error: () => {
        this.errorMsg.set('No se pudo cargar la información de la suscripción.');
        this.loading.set(false);
      },
    });
  }

  actualizarStore(suscripcion: MiSuscripcionResponse): void {
    this.store.setSuscripcion(suscripcion);
    this.errorMsg.set(null);
  }

  porcentaje(recurso: ConsumoRecursoDto): number {
    if (!recurso.limite || recurso.limite === 0) return 0;
    return Math.min(100, Math.round((recurso.usados / recurso.limite) * 100));
  }
}
