/**
 * Recuerda el elemento que abrió un diálogo y le devuelve el foco al cerrarse: `p-dialog` atrapa el
 * foco mientras está abierto, pero no lo devuelve, y quien usa el teclado quedaría al inicio de la
 * página. Uso: `recordar()` al abrir y `(onHide)="foco.devolver()"` en el diálogo.
 */
export class FocoDeDialogo {
  private disparador: HTMLElement | null = null;

  recordar(): void {
    const activo = document.activeElement;
    this.disparador = activo instanceof HTMLElement && activo !== document.body ? activo : null;
  }

  devolver(): void {
    const disparador = this.disparador;
    this.disparador = null;
    // Después de que el diálogo termine de cerrarse y suelte su trampa de foco.
    if (disparador?.isConnected) setTimeout(() => disparador.focus());
  }
}
