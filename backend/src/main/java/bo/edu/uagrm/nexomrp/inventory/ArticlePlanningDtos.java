package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

public final class ArticlePlanningDtos {

    private ArticlePlanningDtos() {
    }

    @Schema(name = "ArticlePlanningParametersRequest")
    public record ArticlePlanningParametersRequest(
            BigDecimal safetyStock,
            BigDecimal reorderPoint,
            BigDecimal minimumLot,
            BigDecimal lotMultiple,
            LotSizingPolicy lotSizingPolicy) {
    }

    @Schema(name = "ArticlePlanningParametersResponse")
    public record ArticlePlanningParametersResponse(
            UUID articleId,
            String articleSku,
            String articleName,
            BigDecimal safetyStock,
            BigDecimal reorderPoint,
            BigDecimal minimumLot,
            BigDecimal lotMultiple,
            LotSizingPolicy lotSizingPolicy) {

        public static ArticlePlanningParametersResponse from(Article article) {
            return new ArticlePlanningParametersResponse(
                    article.getId(),
                    article.getSku(),
                    article.getName(),
                    article.getSafetyStock(),
                    article.getReorderPoint(),
                    article.getMinimumLot(),
                    article.getLotMultiple(),
                    article.getLotSizingPolicy());
        }
    }
}
