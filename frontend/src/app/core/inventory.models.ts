export interface ArticleOption {
  id: string;
  sku: string;
  name: string;
  unit?: string | null;
}

export interface WarehouseOption {
  id: string;
  code: string;
  name: string;
}

export interface InventoryBalance {
  articleId: string;
  articleSku: string;
  articleName: string;
  unit?: string | null;
  warehouseId: string;
  warehouseCode: string;
  warehouseName: string;
  availableQuantity: number | string;
}

export interface InventoryKardexEntry {
  movementId: string;
  movementDate: string;
  movementType: 'ENTRY' | 'OUTPUT' | 'ADJUSTMENT';
  quantity: string | number;
  balanceAfterMovement: string | number;
  referenceCode?: string | null;
  notes?: string | null;
  articleSku: string;
  warehouseCode: string;
}
