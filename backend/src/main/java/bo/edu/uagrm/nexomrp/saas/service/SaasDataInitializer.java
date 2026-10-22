package bo.edu.uagrm.nexomrp.saas.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.saas.model.Empresa;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
import bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository;

@Component
public class SaasDataInitializer implements ApplicationRunner {

    private final EmpresaRepository empresaRepository;
    private final PlanSuscripcionRepository planSuscripcionRepository;
    private final SuscripcionEmpresaRepository suscripcionEmpresaRepository;

    public SaasDataInitializer(
            EmpresaRepository empresaRepository,
            PlanSuscripcionRepository planSuscripcionRepository,
            SuscripcionEmpresaRepository suscripcionEmpresaRepository) {
        this.empresaRepository = empresaRepository;
        this.planSuscripcionRepository = planSuscripcionRepository;
        this.suscripcionEmpresaRepository = suscripcionEmpresaRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // Asegurar planes comerciales estándar si no existen
        PlanSuscripcion enterprise = planSuscripcionRepository.findByNombreIgnoreCase("ENTERPRISE")
                .orElseGet(() -> planSuscripcionRepository.save(new PlanSuscripcion(
                        "ENTERPRISE", null, null, null, true, true, new BigDecimal("349.00"))));

        planSuscripcionRepository.findByNombreIgnoreCase("BASICO")
                .orElseGet(() -> planSuscripcionRepository.save(new PlanSuscripcion(
                        "BASICO", 3, 10, 1, false, false, new BigDecimal("49.00"))));

        planSuscripcionRepository.findByNombreIgnoreCase("PROFESIONAL")
                .orElseGet(() -> planSuscripcionRepository.save(new PlanSuscripcion(
                        "PROFESIONAL", 15, 1000, 5, true, false, new BigDecimal("149.00"))));

        // Asegurar Empresa 1 (DEFAULT)
        Empresa empresaDefault = empresaRepository.findById(1L).orElseGet(() -> {
            Optional<Empresa> byCode = empresaRepository.findByCodigoEmpresa("DEFAULT");
            if (byCode.isPresent()) {
                return byCode.get();
            }
            Empresa emp = new Empresa("DEFAULT", "Empresa Principal Demo", "demo", "MANUFACTURA", "1020304050");
            return empresaRepository.save(emp);
        });

        // Asegurar suscripción ACTIVA en ENTERPRISE para la Empresa 1
        Optional<SuscripcionEmpresa> suscripcionOpt = suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(empresaDefault.getId());
        if (suscripcionOpt.isEmpty()) {
            SuscripcionEmpresa suscripcion = new SuscripcionEmpresa(
                    empresaDefault,
                    enterprise,
                    LocalDate.now().minusDays(1),
                    LocalDate.now().plusYears(10),
                    "ACTIVA",
                    "SISTEMA",
                    BigDecimal.ZERO
            );
            suscripcionEmpresaRepository.save(suscripcion);
        }
    }
}
