package bo.edu.uagrm.nexomrp.security;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/roles")
public class RolController {

    private final RolService rolService;

    public RolController(RolService rolService) {
        this.rolService = rolService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'SUPER_ADMIN')")
    public List<RolDtos.RolResponse> listRoles() {
        return rolService.findAll();
    }

    @GetMapping("/permisos")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public List<RolDtos.PermisoResponse> listPermissions() {
        return rolService.findAllPermissions();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public RolDtos.RolResponse create(@Valid @RequestBody RolDtos.UpsertRolRequest request) {
        return rolService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public RolDtos.RolResponse update(@PathVariable Long id,
            @Valid @RequestBody RolDtos.UpsertRolRequest request) {
        return rolService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public void delete(@PathVariable Long id) {
        rolService.delete(id);
    }
}
