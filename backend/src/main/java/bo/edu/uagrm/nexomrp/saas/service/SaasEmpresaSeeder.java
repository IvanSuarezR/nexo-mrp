package bo.edu.uagrm.nexomrp.saas.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.settings.CalendarioFabrica;
import bo.edu.uagrm.nexomrp.settings.CalendarioFabricaRepository;
import bo.edu.uagrm.nexomrp.settings.ParametroSistema;
import bo.edu.uagrm.nexomrp.settings.ParametroSistemaRepository;

@Service
public class SaasEmpresaSeeder {

    private final ParametroSistemaRepository parametroSistemaRepository;
    private final CalendarioFabricaRepository calendarioFabricaRepository;

    public SaasEmpresaSeeder(
            ParametroSistemaRepository parametroSistemaRepository,
            CalendarioFabricaRepository calendarioFabricaRepository) {
        this.parametroSistemaRepository = parametroSistemaRepository;
        this.calendarioFabricaRepository = calendarioFabricaRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void seedEmpresaNueva(Long nuevaEmpresaId) {
        TenantContext.set(nuevaEmpresaId, false);
        try {
            // 1. ParametroSistema por defecto
            ParametroSistema param = new ParametroSistema(12, "SEMANA", "BOB");
            param.setIdEmpresa(nuevaEmpresaId);
            parametroSistemaRepository.save(param);

            // 2. Calendario de fábrica por defecto para el año actual
            int anioActual = LocalDate.now().getYear();
            LocalDate inicio = LocalDate.of(anioActual, 1, 1);
            LocalDate fin = LocalDate.of(anioActual, 12, 31);

            List<CalendarioFabrica> dias = new ArrayList<>();
            for (LocalDate fecha = inicio; !fecha.isAfter(fin); fecha = fecha.plusDays(1)) {
                boolean laborable = fecha.getDayOfWeek().getValue() <= 5;
                String motivo = laborable ? null : "Fin de semana";
                CalendarioFabrica dia = new CalendarioFabrica(fecha, laborable, motivo);
                dia.setIdEmpresa(nuevaEmpresaId);
                dias.add(dia);
            }
            calendarioFabricaRepository.saveAll(dias);
        } finally {
            TenantContext.clear();
        }
    }
}
