import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  OnInit,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { SelectModule } from 'primeng/select';
import { SaasApiService } from '../../data/saas-api.service';
import { TenantResumenDto, nombrePlan } from '../../data/saas.models';
import { BitacoraVisor } from './bitacora-visor';

interface Cadena {
  id: number | null;
  nombre: string;
  detalle: string;
}

/**
 * Bitácoras para el Super Admin: la de la plataforma (sus propias operaciones) y la de cada empresa,
 * que se abren con la clave de la bitácora.
 */
@Component({
  selector: 'app-bitacoras-plataforma',
  standalone: true,
  imports: [FormsModule, SelectModule, BitacoraVisor],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="mx-auto max-w-7xl space-y-4">
      <header>
        <h1 class="text-lg font-bold tracking-tight text-ink sm:text-xl">Bitácoras</h1>
        <p class="mt-0.5 text-meta text-muted">
          Quién hizo cada operación, cuándo y desde dónde: en la plataforma y en cada empresa. Los registros no se pueden
          modificar ni borrar.
        </p>
      </header>

      <div class="grid gap-4 lg:grid-cols-[17rem_minmax(0,1fr)]">
        <!-- Selector de cadena: lista en escritorio, desplegable en el celular -->
        <div class="lg:hidden">
          <div class="flex flex-col gap-1 text-meta font-semibold text-ink">
            <label for="cadena-movil">Bitácora</label>
            <p-select inputId="cadena-movil" [options]="cadenas()" optionLabel="nombre" optionValue="id" [ngModel]="seleccion()"
              (ngModelChange)="elegir($event)" [filter]="true" filterBy="nombre" class="w-full" appendTo="body" />
          </div>
        </div>
        <nav class="hidden h-fit overflow-hidden rounded-xl border border-line bg-card shadow-xs lg:block" aria-label="Bitácoras">
          <div class="border-b border-line p-2">
            <label for="buscar-cadena" class="mb-1 block text-meta font-semibold text-ink">Buscar empresa</label>
            <div class="relative">
              <i class="pi pi-search pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-meta text-muted" aria-hidden="true"></i>
              <input id="buscar-cadena" type="search" [ngModel]="busqueda()" (ngModelChange)="busqueda.set($event)" placeholder="Nombre de la empresa"
                class="h-9 w-full rounded-lg border border-line bg-card pl-8 pr-3 text-meta text-ink outline-none focus:border-brand" />
            </div>
          </div>
          <!-- Flechas: cambian de bitácora; Enter lleva el foco al visor (patrón de panel dividido) -->
          <ul #lista class="max-h-[60vh] overflow-y-auto py-1">
            @for (cadena of cadenasFiltradas(); track cadena.id; let i = $index) {
              <li>
                <button type="button" (click)="elegir(cadena.id)" (keydown)="alTeclado($event, i)" [attr.aria-current]="seleccion() === cadena.id ? 'page' : null"
                  class="flex w-full flex-col items-start px-3 py-2 text-left"
                  [class]="seleccion() === cadena.id ? 'bg-brand-soft' : 'hover:bg-subtle'">
                  <span class="flex items-center gap-1.5 text-meta font-semibold" [class]="seleccion() === cadena.id ? 'text-brand' : 'text-ink'">
                    <i class="pi text-[11px]" [class.pi-server]="cadena.id === null" [class.pi-building]="cadena.id !== null" aria-hidden="true"></i>
                    {{ cadena.nombre }}
                  </span>
                  <span class="text-meta text-muted">{{ cadena.detalle }}</span>
                </button>
              </li>
            }
          </ul>
        </nav>

        <section class="min-w-0 space-y-3" aria-live="polite">
          <h2 #titulo tabindex="-1" class="text-sm font-bold text-ink outline-none">{{ cadenaActual().nombre }}</h2>
          <app-bitacora-visor [idEmpresa]="seleccion()" />
        </section>
      </div>
    </div>
  `,
})
export class BitacorasPlataforma implements OnInit {
  private readonly api = inject(SaasApiService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  private readonly lista = viewChild<ElementRef<HTMLElement>>('lista');
  private readonly titulo = viewChild<ElementRef<HTMLElement>>('titulo');

  private readonly empresas = signal<TenantResumenDto[]>([]);
  protected readonly seleccion = signal<number | null>(null);
  protected readonly busqueda = signal('');

  protected readonly cadenas = computed<Cadena[]>(() => [
    { id: null, nombre: 'Plataforma (Super Admin)', detalle: 'Pagos, suspensiones y cuentas de plataforma' },
    ...this.empresas().map((e) => ({
      id: e.idEmpresa,
      nombre: e.razonSocial,
      detalle: `Plan ${nombrePlan(e.planActual)}${e.nit ? ' · NIT ' + e.nit : ''}`,
    })),
  ]);

  protected readonly cadenasFiltradas = computed(() => {
    const texto = this.busqueda().trim().toLowerCase();
    return this.cadenas().filter((c) => !texto || c.id === null || c.nombre.toLowerCase().includes(texto));
  });

  protected readonly cadenaActual = computed(
    () => this.cadenas().find((c) => c.id === this.seleccion()) ?? this.cadenas()[0],
  );

  ngOnInit(): void {
    const empresa = Number(this.route.snapshot.queryParamMap.get('empresa'));
    if (Number.isInteger(empresa) && empresa > 0) {
      this.seleccion.set(empresa);
    }
    this.api
      .getTenantsSuperAdmin()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({ next: (empresas) => this.empresas.set(empresas), error: () => this.empresas.set([]) });
  }

  /** ↑ y ↓ eligen la bitácora anterior o siguiente; Enter la abre y lleva el foco al visor. */
  protected alTeclado(evento: KeyboardEvent, indice: number): void {
    const cadenas = this.cadenasFiltradas();
    if (evento.key === 'ArrowDown' || evento.key === 'ArrowUp') {
      evento.preventDefault();
      const destino = Math.min(Math.max(indice + (evento.key === 'ArrowDown' ? 1 : -1), 0), cadenas.length - 1);
      this.elegir(cadenas[destino].id);
      this.lista()?.nativeElement.querySelectorAll('button')[destino]?.focus();
    } else if (evento.key === 'Enter') {
      evento.preventDefault();
      this.elegir(cadenas[indice].id);
      this.titulo()?.nativeElement.focus();
    }
  }

  protected elegir(id: number | null): void {
    this.seleccion.set(id);
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { empresa: id ?? null },
      replaceUrl: true,
    });
  }
}
