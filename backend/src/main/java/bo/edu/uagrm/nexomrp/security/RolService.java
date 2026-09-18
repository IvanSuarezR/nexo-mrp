package bo.edu.uagrm.nexomrp.security;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RolService {

    private final RolRepository rolRepository;

    public RolService(RolRepository rolRepository) {
        this.rolRepository = rolRepository;
    }

    @Transactional(readOnly = true)
    public List<RolDtos.RolResponse> findAll() {
        return rolRepository.findAllWithPermisos().stream()
                .map(RolDtos.RolResponse::from)
                .toList();
    }
}
