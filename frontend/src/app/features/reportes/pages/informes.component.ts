import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { MessageService } from 'primeng/api';
import { ToastModule } from 'primeng/toast';
import { AuthService } from '@core/auth/auth.service';
import { AsistenteVoz } from '../components/asistente-voz/asistente-voz';
import { CatalogoReportes } from '../components/catalogo-reportes/catalogo-reportes';
import { ConsultasQbe } from '../components/consultas-qbe/consultas-qbe';
import { TableroBi } from '../components/tablero-bi/tablero-bi';
import { QbeEstado } from '../services/qbe-estado';

/** Centro de reportes: una pestaña por nivel. Consultas QBE y Tablero BI comparten la consulta activa. */
@Component({
  selector: 'app-informes',
  standalone: true,
  imports: [AsistenteVoz, CatalogoReportes, ConsultasQbe, TableroBi, ToastModule],
  providers: [MessageService, QbeEstado],
  templateUrl: './informes.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class InformesComponent {
  private readonly auth = inject(AuthService);
  protected readonly q = inject(QbeEstado);

  /** El asistente por voz es del plan Avanzado: sin el módulo no se muestra su pestaña. */
  readonly asistenteVozDisponible = computed(() => this.auth.hasModule('REPORTES_IA'));
}
