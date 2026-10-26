import { Injectable, signal } from '@angular/core';

const AUDIT_TENANT_KEY = 'nexomrp.auditTenantId';

@Injectable({ providedIn: 'root' })
export class TenantAuditContextService {
  private readonly selectedTenantState = signal<number | null>(this.readSelectedTenant());
  readonly selectedTenantId = this.selectedTenantState.asReadonly();

  selectTenant(idEmpresa: number): void {
    if (!Number.isSafeInteger(idEmpresa) || idEmpresa <= 0) {
      throw new RangeError('El identificador de empresa debe ser un entero positivo.');
    }
    sessionStorage.setItem(AUDIT_TENANT_KEY, String(idEmpresa));
    this.selectedTenantState.set(idEmpresa);
  }

  clear(): void {
    sessionStorage.removeItem(AUDIT_TENANT_KEY);
    this.selectedTenantState.set(null);
  }

  private readSelectedTenant(): number | null {
    if (typeof sessionStorage === 'undefined') {
      return null;
    }
    const value = Number(sessionStorage.getItem(AUDIT_TENANT_KEY));
    return Number.isSafeInteger(value) && value > 0 ? value : null;
  }
}
