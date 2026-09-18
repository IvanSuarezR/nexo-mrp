package bo.edu.uagrm.nexomrp.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import bo.edu.uagrm.nexomrp.inventory.ArticlePlanningDtos.ArticlePlanningParametersRequest;
import bo.edu.uagrm.nexomrp.inventory.ArticlePlanningDtos.ArticlePlanningParametersResponse;

@ExtendWith(MockitoExtension.class)
class ArticlePlanningServiceTest {

    @Mock
    private ArticleRepository articleRepository;

    private ArticlePlanningService articlePlanningService;
    private UUID articleId;

    @BeforeEach
    void setUp() {
        articlePlanningService = new ArticlePlanningService(articleRepository);
        articleId = UUID.randomUUID();
    }

    @Test
    void getParameters_returnsCurrentArticleSettings() {
        Article article = new Article("SKU-001", "Tornillo M8", "Unidad");
        article.setId(articleId);
        article.setSafetyStock(new BigDecimal("12.50"));
        article.setReorderPoint(new BigDecimal("18.00"));
        article.setMinimumLot(new BigDecimal("25.00"));
        article.setLotMultiple(new BigDecimal("5.00"));
        article.setLotSizingPolicy(LotSizingPolicy.FIXED_QUANTITY);

        when(articleRepository.findById(articleId)).thenReturn(Optional.of(article));

        ArticlePlanningParametersResponse response = articlePlanningService.getParameters(articleId);

        assertThat(response.articleId()).isEqualTo(articleId);
        assertThat(response.safetyStock()).isEqualByComparingTo("12.50");
        assertThat(response.lotSizingPolicy()).isEqualTo(LotSizingPolicy.FIXED_QUANTITY);
    }

    @Test
    void updateParameters_rejectsNegativeMinimumLot() {
        ArticlePlanningParametersRequest request = new ArticlePlanningParametersRequest(
                new BigDecimal("10.00"),
                new BigDecimal("20.00"),
                new BigDecimal("-1.00"),
                new BigDecimal("5.00"),
                LotSizingPolicy.LOT_FOR_LOT);

        assertThatThrownBy(() -> articlePlanningService.updateParameters(articleId, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("mínimo");
    }

    @Test
    void updateParameters_rejectsZeroMultiple() {
        ArticlePlanningParametersRequest request = new ArticlePlanningParametersRequest(
                new BigDecimal("10.00"),
                new BigDecimal("20.00"),
                new BigDecimal("25.00"),
                BigDecimal.ZERO,
                LotSizingPolicy.FIXED_QUANTITY);

        assertThatThrownBy(() -> articlePlanningService.updateParameters(articleId, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("múltiplo");
    }
}
