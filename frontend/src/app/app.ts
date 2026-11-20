import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { ConfirmDialog } from 'primeng/confirmdialog';
import { Toast } from 'primeng/toast';
import { TraduccionPantalla } from '@core/i18n/traduccion-pantalla';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, Toast, ConfirmDialog],
  templateUrl: './app.html',
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class App {
  constructor() {
    // Requisito 5: con el idioma en inglés, la pantalla se traduce con el diccionario de textos.
    inject(TraduccionPantalla).iniciar();
  }
}
