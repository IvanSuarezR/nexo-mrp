import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize, forkJoin } from 'rxjs';
import { ApiError } from '../../core/auth.models';
import {
  AbcClass,
  Article,
  ArticleOrigin,
  ArticleRequest,
  ArticleType,
  UnitOfMeasure,
} from '../../core/catalog.models';

@Component({
  selector: 'app-articles',
  imports: [FormsModule, ReactiveFormsModule],
  templateUrl: './articles.html',
  styleUrl: './articles.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Articles {
  private readonly http = inject(HttpClient);
  protected readonly articles = signal<Article[]>([]);
  protected readonly units = signal<UnitOfMeasure[]>([]);
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly error = signal('');
  protected readonly notice = signal('');
  protected readonly editingId = signal<number | null>(null);
  protected readonly formOpen = signal(false);
  protected readonly search = new FormControl('', { nonNullable: true });
  protected readonly typeFilter = new FormControl<ArticleType | ''>('', { nonNullable: true });
  protected readonly abcClasses: AbcClass[] = ['A', 'B', 'C'];
  protected readonly types: ArticleType[] = [
    'PRODUCTO_TERMINADO',
    'SUBENSAMBLE',
    'COMPONENTE',
    'MATERIA_PRIMA',
  ];
  protected readonly origins: ArticleOrigin[] = ['COMPRADO', 'FABRICADO', 'FANTASMA'];
  protected readonly form = new FormGroup({
    idUnidad: new FormControl<number | null>(null, { validators: [Validators.required] }),
    codigo: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(50)],
    }),
    descripcion: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(255)],
    }),
    tipo: new FormControl<ArticleType | null>(null, { validators: [Validators.required] }),
    origen: new FormControl<ArticleOrigin>('COMPRADO', { nonNullable: true }),
    leadTime: new FormControl<number | null>(0, {
      validators: [Validators.required, Validators.min(0)],
    }),
  });

  constructor() {
    this.load();
  }

  protected visibleArticles(): Article[] {
    const query = this.search.value.trim().toLowerCase();
    const type = this.typeFilter.value;
    return this.articles().filter((article) => {
      const matchesQuery =
        !query ||
        article.codigo.toLowerCase().includes(query) ||
        article.descripcion.toLowerCase().includes(query);
      return matchesQuery && (!type || article.tipo === type);
    });
  }

  protected openCreate(): void {
    this.resetForm();
    this.formOpen.set(true);
  }

  protected submit(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }

    const value = this.form.getRawValue();
    const request: ArticleRequest = {
      idUnidad: value.idUnidad as number,
      codigo: value.codigo,
      descripcion: value.descripcion,
      tipo: value.tipo as ArticleType,
      origen: value.origen,
      leadTime: value.leadTime as number,
    };
    const id = this.editingId();
    this.saving.set(true);
    this.error.set('');

    const operation = id === null
      ? this.http.post<Article>('/api/articulos', request)
      : this.http.put<Article>(`/api/articulos/${id}`, { ...request, activo: this.findArticle(id)?.activo });

    operation.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: (article) => {
        this.articles.update((current) => {
          const next = id === null
            ? [...current, article]
            : current.map((item) => item.id === article.id ? article : item);
          return next.sort((a, b) => a.codigo.localeCompare(b.codigo));
        });
        this.resetForm();
      },
      error: (response: HttpErrorResponse) => this.showError(response),
    });
  }

  protected edit(article: Article): void {
    this.editingId.set(article.id);
    this.formOpen.set(true);
    this.form.setValue({
      idUnidad: article.idUnidad,
      codigo: article.codigo,
      descripcion: article.descripcion,
      tipo: article.tipo,
      origen: article.origen,
      leadTime: article.leadTime,
    });
    this.error.set('');
  }

  protected disable(article: Article): void {
    if (!article.activo || this.saving()) {
      return;
    }

    this.saving.set(true);
    this.error.set('');
    this.http.delete<void>(`/api/articulos/${article.id}`).pipe(finalize(() => this.saving.set(false))).subscribe({
      next: () => this.articles.update((current) =>
        current.map((item) => item.id === article.id ? { ...item, activo: false } : item),
      ),
      error: (response: HttpErrorResponse) => this.showError(response),
    });
  }

  protected activate(article: Article): void {
    if (article.activo || this.saving()) {
      return;
    }

    this.saving.set(true);
    this.error.set('');
    this.http.put<Article>(`/api/articulos/${article.id}/activar`, {})
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (updated) => this.articles.update((current) =>
          current.map((item) => item.id === updated.id ? updated : item),
        ),
        error: (response: HttpErrorResponse) => this.showError(response),
      });
  }

  protected updateAbc(article: Article, value: string): void {
    const clase = value as AbcClass;
    if (!this.abcClasses.includes(clase) || this.saving()) {
      return;
    }

    this.saving.set(true);
    this.error.set('');
    this.http.put<Article>(`/api/articulos/${article.id}/clase-abc`, { clase })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: () => this.loadArticles(),
        error: (response: HttpErrorResponse) => this.showError(response),
      });
  }

  protected calculateAbc(): void {
    if (this.saving()) {
      return;
    }

    this.saving.set(true);
    this.error.set('');
    this.notice.set('');
    this.http.post<Article[]>('/api/articulos/calcular-abc', {}, { observe: 'response' })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (response) => {
          const count = response.headers.get('X-ABC-Processed-Count');
          this.notice.set(count
            ? `Clasificación ABC realizada correctamente. ${count} artículo(s) procesado(s).`
            : 'Clasificación ABC realizada correctamente.');
          this.loadArticles();
        },
        error: (response: HttpErrorResponse) => this.showError(response),
      });
  }

  protected resetForm(): void {
    this.editingId.set(null);
    this.formOpen.set(false);
    this.error.set('');
    this.form.reset({
      idUnidad: null,
      codigo: '',
      descripcion: '',
      tipo: null,
      origen: 'COMPRADO',
      leadTime: 0,
    });
  }

  protected typeLabel(type: ArticleType): string {
    return type.replaceAll('_', ' ');
  }

  protected hasError(control: FormControl | null, error: string): boolean {
    return !!control?.touched && control.hasError(error);
  }

  private load(): void {
    forkJoin({
      articles: this.http.get<Article[]>('/api/articulos'),
      units: this.http.get<UnitOfMeasure[]>('/api/unidades-medida'),
    }).pipe(finalize(() => this.loading.set(false))).subscribe({
      next: ({ articles, units }) => {
        this.articles.set(this.asArticles(articles));
        this.units.set(units);
      },
      error: (response: HttpErrorResponse) => this.showError(response),
    });
  }

  private loadArticles(): void {
    this.http.get<Article[]>('/api/articulos').subscribe({
      next: (articles) => this.articles.set(this.asArticles(articles)),
      error: (response: HttpErrorResponse) => this.showError(response),
    });
  }

  private asArticles(value: Article[] | null): Article[] {
    return Array.isArray(value) ? value : [];
  }

  private findArticle(id: number): Article | undefined {
    return this.articles().find((article) => article.id === id);
  }

  private showError(response: HttpErrorResponse): void {
    const apiError = response.error as ApiError | undefined;
    this.notice.set('');
    this.error.set(apiError?.message || 'No fue posible completar la operación.');
  }
}
