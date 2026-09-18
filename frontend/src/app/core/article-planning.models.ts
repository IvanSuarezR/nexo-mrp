export type LotSizingPolicy = 'LOT_FOR_LOT' | 'FIXED_QUANTITY';

export interface ArticlePlanningParametersRequest {
  safetyStock: number;
  reorderPoint: number;
  minimumLot: number;
  lotMultiple: number;
  lotSizingPolicy: LotSizingPolicy;
}

export interface ArticlePlanningParametersResponse {
  articleId: string;
  articleSku: string;
  articleName: string;
  safetyStock: number;
  reorderPoint: number;
  minimumLot: number;
  lotMultiple: number;
  lotSizingPolicy: LotSizingPolicy;
}
