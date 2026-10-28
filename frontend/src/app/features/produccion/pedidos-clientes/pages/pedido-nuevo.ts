import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import {
  FormArray,
  FormBuilder,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MessageService } from 'primeng/api';
import { InputNumberModule } from 'primeng/inputnumber';
import { SelectModule } from 'primeng/select';
import { TooltipModule } from 'primeng/tooltip';
import { ArticuloResponse } from '@shared/models/articulo.models';
import { LineaPedidoRequest, PedidoRequest } from '../models/pedido.models';
import { PedidosService } from '../services/pedidos.service';
import { PedidosStore } from '../services/pedidos.store';

function hoyIso(): string {
  const hoy = new Date();
  const mes = String(hoy.getMonth() + 1).padStart(2, '0');
  const dia = String(hoy.getDate()).padStart(2, '0');
  return `${hoy.getFullYear()}-${mes}-${dia}`;
}

@Component({
  selector: 'app-pedido-nuevo-page',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    RouterLink,
    SelectModule,
    InputNumberModule,
    TooltipModule,
  ],
  templateUrl: './pedido-nuevo.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PedidoNuevoPage implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly pedidosService = inject(PedidosService);
  private readonly store = inject(PedidosStore);
  private readonly router = inject(Router);
  private readonly messageService = inject(MessageService);

  readonly saving = signal<boolean>(false);
  readonly generalError = signal<string | null>(null);
  readonly catalogo = signal<ArticuloResponse[]>([]);
  readonly loadingCatalogo = signal<boolean>(false);

  readonly fechaMinima = signal<string>(hoyIso());

  readonly form: FormGroup = this.fb.group({
    codigoPedido: ['', [Validators.maxLength(50)]],
    cliente: ['', [Validators.required, Validators.maxLength(150)]],
    fechaComprometida: [hoyIso(), [Validators.required]],
    observaciones: [''],
    lineas: this.fb.array<FormGroup>([]),
  });

  get lineas(): FormArray<FormGroup> {
    return this.form.get('lineas') as FormArray<FormGroup>;
  }

  get lineasControls(): FormGroup[] {
    return this.lineas.controls;
  }

  readonly articuloOpciones = computed(() => {
    return this.catalogo().map((a) => ({
      value: a.id,
      label: `${a.codigo} – ${a.descripcion}`,
      simbolo: a.simboloUnidad || a.nombreUnidad || 'PZA',
    }));
  });

  readonly totalLineas = computed(() => this.lineas.length);

  readonly totalCantidad = computed(() => {
    let sum = 0;
    for (const ctrl of this.lineas.controls) {
      const val = ctrl.get('cantidad')?.value;
      if (typeof val === 'number' && !isNaN(val)) {
        sum += val;
      }
    }
    return sum;
  });

  ngOnInit(): void {
    this.cargarCatalogo();
    this.agregarLinea();
  }

  private crearLinea(idArticulo: number | null = null, cantidad: number | null = null): FormGroup {
    return this.fb.group({
      idArticulo: [idArticulo, [Validators.required]],
      cantidad: [cantidad, [Validators.required, Validators.min(0.0001)]],
    });
  }

  private cargarCatalogo(): void {
    this.loadingCatalogo.set(true);
    this.pedidosService.getArticulos({ tipo: 'PRODUCTO_TERMINADO' }).subscribe({
      next: (data) => {
        this.catalogo.set(data ?? []);
        this.loadingCatalogo.set(false);
      },
      error: () => {
        this.catalogo.set([]);
        this.loadingCatalogo.set(false);
      },
    });
  }

  agregarLinea(): void {
    this.lineas.push(this.crearLinea());
  }

  quitarLinea(index: number): void {
    if (this.lineas.length <= 1) return;
    this.lineas.removeAt(index);
  }

  getUnidadMedida(idArticulo: number | null): string {
    if (!idArticulo) return '—';
    const art = this.catalogo().find((a) => a.id === idArticulo);
    return art?.simboloUnidad || art?.nombreUnidad || 'PZA';
  }

  isInvalid(controlName: string): boolean {
    const c = this.form.get(controlName);
    return Boolean(c && c.invalid && (c.dirty || c.touched));
  }

  esLineaInvalida(index: number, controlName: string): boolean {
    const linea = this.lineas.at(index);
    const c = linea?.get(controlName);
    return Boolean(c && c.invalid && (c.dirty || c.touched));
  }

  cancelar(): void {
    this.router.navigate(['/produccion/pedidos-clientes']);
  }

  guardar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue() as {
      codigoPedido: string;
      cliente: string;
      fechaComprometida: string;
      observaciones?: string;
      lineas: { idArticulo: number | null; cantidad: number | null }[];
    };

    const request: PedidoRequest = {
      codigoPedido: raw.codigoPedido?.trim() || null,
      cliente: raw.cliente.trim(),
      fechaComprometida: raw.fechaComprometida,
      lineas: raw.lineas.map<LineaPedidoRequest>((l) => ({
        idArticulo: l.idArticulo as number,
        cantidad: l.cantidad as number,
      })),
    };

    this.saving.set(true);
    this.generalError.set(null);

    this.pedidosService.crearPedido(request).subscribe({
      next: (resp) => {
        this.saving.set(false);
        this.messageService.add({
          severity: 'success',
          summary: 'Pedido Registrado',
          detail: `Se registró correctamente el pedido ${resp.codigoPedido}`,
        });
        this.store.agregarPedidoLocal(resp);
        this.router.navigate(['/produccion/pedidos-clientes']);
      },
      error: (err: HttpErrorResponse) => {
        this.saving.set(false);
        if (err.status === 409) {
          const msg = err.error?.message ?? err.error?.detail ?? 'Ya existe un pedido con ese código.';
          this.generalError.set(msg);
          this.messageService.add({ severity: 'warn', summary: 'Conflicto', detail: msg });
          return;
        }
        if (err.status === 400 || err.status === 404) {
          const msg = err.error?.message ?? err.error?.detail ?? 'Datos del pedido inválidos o producto inactivo.';
          this.generalError.set(msg);
          return;
        }
        this.generalError.set('Error inesperado al guardar el pedido. Intente nuevamente.');
      },
    });
  }
}
