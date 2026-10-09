import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { MessageModule } from 'primeng/message';

@Component({
  selector: 'app-block-error',
  standalone: true,
  imports: [MessageModule],
  template: `
    <div class="flex flex-col items-start gap-2 py-2">
      <p-message severity="error" size="small">{{ message() }}</p-message>
      <button
        type="button"
        (click)="retry.emit()"
        class="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-ink bg-card hover:bg-app-bg border border-line rounded-lg transition-colors cursor-pointer"
      >
        <i class="pi pi-refresh text-[11px]"></i>
        Reintentar
      </button>
    </div>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BlockError {
  readonly message = input.required<string>();
  readonly retry = output<void>();
}
