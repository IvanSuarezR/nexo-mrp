import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  HostListener,
  input,
  output,
  viewChild,
} from '@angular/core';

@Component({
  selector: 'app-modal-base',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (isOpen()) {
      <div
        class="fixed inset-0 z-50 flex items-center justify-center p-4 sm:p-6 overflow-y-auto bg-slate-900/60 backdrop-blur-xs transition-opacity animate-in fade-in duration-200"
        (click)="onBackdropClick($event)"
        role="dialog"
        aria-modal="true"
        [attr.aria-label]="title()"
      >
        <div
          #modalContainer
          (click)="$event.stopPropagation()"
          class="relative w-full {{ maxWidthClass() }} bg-white rounded-2xl shadow-2xl border border-slate-200/90 flex flex-col max-h-[90vh] overflow-hidden my-auto animate-in zoom-in-95 duration-200"
        >
          <!-- Header del Modal -->
          <div class="px-6 py-4 border-b border-slate-100 flex items-center justify-between shrink-0 bg-white">
            <div class="flex-1 min-w-0 pr-3">
              <ng-content select="[modal-header]"></ng-content>
            </div>
            <button
              type="button"
              (click)="handleClose()"
              class="w-8 h-8 rounded-lg flex items-center justify-center text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors shrink-0 focus:outline-none focus:ring-2 focus:ring-slate-300"
              title="Cerrar modal"
              aria-label="Cerrar modal"
            >
              <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12" />
              </svg>
            </button>
          </div>

          <!-- Cuerpo con Scroll Interno -->
          <div class="flex-1 overflow-y-auto p-6 space-y-5 custom-scrollbar bg-slate-50/50">
            <ng-content select="[modal-body]"></ng-content>
          </div>

          <!-- Footer Fijo -->
          <div class="px-6 py-3.5 border-t border-slate-100 bg-white shrink-0">
            <ng-content select="[modal-footer]"></ng-content>
          </div>
        </div>
      </div>
    }
  `,
})
export class ModalBase {
  readonly isOpen = input.required<boolean>();
  readonly title = input<string>('Modal');
  readonly maxWidthClass = input<string>('max-w-lg');
  readonly hasUnsavedChanges = input<boolean>(false);

  readonly close = output<void>();

  private readonly modalContainer = viewChild<ElementRef<HTMLElement>>('modalContainer');

  @HostListener('document:keydown.escape', ['$event'])
  onEscape(event: Event): void {
    if (!this.isOpen()) return;
    event.preventDefault();
    this.handleClose();
  }

  @HostListener('document:keydown.tab', ['$event'])
  onTab(event: Event): void {
    if (!this.isOpen()) return;
    const kEvent = event as KeyboardEvent;
    const container = this.modalContainer()?.nativeElement;
    if (!container) return;

    const focusable = container.querySelectorAll<HTMLElement>(
      'button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])'
    );
    if (!focusable.length) return;

    const first = focusable[0];
    const last = focusable[focusable.length - 1];

    if (kEvent.shiftKey && document.activeElement === first) {
      kEvent.preventDefault();
      last.focus();
    } else if (!kEvent.shiftKey && document.activeElement === last) {
      kEvent.preventDefault();
      first.focus();
    }
  }

  onBackdropClick(event: MouseEvent): void {
    if (event.target === event.currentTarget) {
      this.handleClose();
    }
  }

  handleClose(): void {
    if (this.hasUnsavedChanges()) {
      const confirmed = window.confirm(
        'Tienes cambios sin guardar. ¿Estás seguro de que deseas cerrar sin guardar?'
      );
      if (!confirmed) return;
    }
    this.close.emit();
  }
}
