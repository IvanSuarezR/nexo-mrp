package bo.edu.uagrm.nexomrp.inventory;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.inventory.ArticlePlanningDtos.ArticlePlanningParametersRequest;
import bo.edu.uagrm.nexomrp.inventory.ArticlePlanningDtos.ArticlePlanningParametersResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/articles")
@Tag(name = "Artículos", description = "Parámetros de planificación por artículo")
public class ArticlePlanningController {

    private final ArticlePlanningService articlePlanningService;

    public ArticlePlanningController(ArticlePlanningService articlePlanningService) {
        this.articlePlanningService = articlePlanningService;
    }

    @GetMapping("/{articleId}/planning")
    @Operation(summary = "Parámetros de planificación", description = "Obtiene los parámetros de planificación de un artículo.")
    @ApiResponse(responseCode = "200", description = "Parámetros obtenidos")
    public ResponseEntity<ArticlePlanningParametersResponse> getParameters(
            @Parameter(description = "Identificador del artículo", required = true)
            @PathVariable UUID articleId) {
        return ResponseEntity.ok(articlePlanningService.getParameters(articleId));
    }

    @PutMapping("/{articleId}/planning")
    @Operation(summary = "Actualizar parámetros de planificación", description = "Actualiza stock de seguridad, punto de reorden, lote mínimo y política de dimensionamiento.")
    @ApiResponse(responseCode = "200", description = "Parámetros actualizados")
    public ResponseEntity<ArticlePlanningParametersResponse> updateParameters(
            @Parameter(description = "Identificador del artículo", required = true)
            @PathVariable UUID articleId,
            @Valid @RequestBody ArticlePlanningParametersRequest request) {
        return ResponseEntity.ok(articlePlanningService.updateParameters(articleId, request));
    }
}
