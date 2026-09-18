package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.inventory.ArticlePlanningDtos.ArticlePlanningParametersRequest;
import bo.edu.uagrm.nexomrp.inventory.ArticlePlanningDtos.ArticlePlanningParametersResponse;

@Service
@Transactional(readOnly = true)
public class ArticlePlanningService {

    private final ArticleRepository articleRepository;

    public ArticlePlanningService(ArticleRepository articleRepository) {
        this.articleRepository = articleRepository;
    }

    public ArticlePlanningParametersResponse getParameters(UUID articleId) {
        Article article = findArticle(articleId);
        return ArticlePlanningParametersResponse.from(article);
    }

    @Transactional
    public ArticlePlanningParametersResponse updateParameters(UUID articleId, ArticlePlanningParametersRequest request) {
        validateRequest(request);
        Article article = findArticle(articleId);

        article.setSafetyStock(request.safetyStock());
        article.setReorderPoint(request.reorderPoint());
        article.setMinimumLot(request.minimumLot());
        article.setLotMultiple(request.lotMultiple());
        article.setLotSizingPolicy(request.lotSizingPolicy());

        return ArticlePlanningParametersResponse.from(articleRepository.save(article));
    }

    private Article findArticle(UUID articleId) {
        return articleRepository.findById(articleId)
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado"));
    }

    private void validateRequest(ArticlePlanningParametersRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Los parámetros de planificación son obligatorios");
        }
        if (request.safetyStock() == null || request.safetyStock().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El stock de seguridad no puede ser negativo");
        }
        if (request.reorderPoint() == null || request.reorderPoint().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El punto de reorden no puede ser negativo");
        }
        if (request.minimumLot() == null || request.minimumLot().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El lote mínimo no puede ser negativo");
        }
        if (request.lotMultiple() == null || request.lotMultiple().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("El lote múltiplo debe ser mayor a cero");
        }
        if (request.lotSizingPolicy() == null) {
            throw new IllegalArgumentException("La política de dimensionamiento de lote es obligatoria");
        }
    }
}
