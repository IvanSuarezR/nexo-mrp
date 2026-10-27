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
        seedEmpresaNueva(nuevaEmpresaId, 5, 12);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void seedEmpresaNueva(Long nuevaEmpresaId, Integer diasLaborales, Integer horizonteSemanas) {
        int dias = (diasLaborales != null && diasLaborales >= 5 && diasLaborales <= 7) ? diasLaborales : 5;
        int horizonte = (horizonteSemanas != null && horizonteSemanas > 0) ? horizonteSemanas : 12;

        // 1. ParametroSistema según horizonte del onboarding
        ParametroSistema param = new ParametroSistema(horizonte, "SEMANA", "BOB");
        param.setIdEmpresa(nuevaEmpresaId);
        parametroSistemaRepository.save(param);

        // 2. Calendario de fábrica según días laborables semanales elegidos
        int anioActual = LocalDate.now().getYear();
        LocalDate inicio = LocalDate.of(anioActual, 1, 1);
        LocalDate fin = LocalDate.of(anioActual, 12, 31);

        List<CalendarioFabrica> listaDias = new ArrayList<>();
        for (LocalDate fecha = inicio; !fecha.isAfter(fin); fecha = fecha.plusDays(1)) {
            boolean laborable = fecha.getDayOfWeek().getValue() <= dias;
            String motivo = laborable ? null : "Fin de semana";
            CalendarioFabrica dia = new CalendarioFabrica(fecha, laborable, motivo);
            dia.setIdEmpresa(nuevaEmpresaId);
            listaDias.add(dia);
        }
        calendarioFabricaRepository.saveAll(listaDias);
    }
}
