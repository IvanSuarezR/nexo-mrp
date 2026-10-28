package bo.edu.uagrm.nexomrp.saas.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.saas.model.Empresa;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
import bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository;

@Component
@Profile({"test", "local"})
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
        // 1. Asegurar Plan GRATIS
        PlanSuscripcion gratis = planSuscripcionRepository.findByNombreIgnoreCase("GRATIS")
                .orElseGet(() -> planSuscripcionRepository.save(new PlanSuscripcion(
                        "GRATIS", 1, 50, 1, false, false, new BigDecimal("0.00"), new BigDecimal("0.00"))));
        gratis.setMaxUsuarios(1);
        gratis.setMaxArticulos(50);
        gratis.setMaxAlmacenes(1);
        gratis.setBackupsAutomaticos(false);
        gratis.setReportesVozIa(false);
        gratis.setPrecioMensual(new BigDecimal("0.00"));
        gratis.setPrecioAnual(new BigDecimal("0.00"));
        gratis.setModulos(java.util.Set.of("CATALOGO", "INVENTARIOS"));
        planSuscripcionRepository.save(gratis);

        // 2. Asegurar Plan BASICO
        PlanSuscripcion basico = planSuscripcionRepository.findByNombreIgnoreCase("BASICO")
                .orElseGet(() -> planSuscripcionRepository.save(new PlanSuscripcion(
                        "BASICO", 3, 200, 2, false, false, new BigDecimal("9.00"), new BigDecimal("86.40"))));
        basico.setMaxUsuarios(3);
        basico.setMaxArticulos(200);
        basico.setMaxAlmacenes(2);
        basico.setBackupsAutomaticos(false);
        basico.setReportesVozIa(false);
        basico.setPrecioMensual(new BigDecimal("9.00"));
        basico.setPrecioAnual(new BigDecimal("86.40"));
        basico.setModulos(java.util.Set.of("CATALOGO", "INVENTARIOS", "PRODUCCION_BASICA"));
        planSuscripcionRepository.save(basico);

        // 3. Asegurar Plan INTERMEDIO (migra PROFESIONAL si existía)
        PlanSuscripcion intermedio = planSuscripcionRepository.findByNombreIgnoreCase("INTERMEDIO")
                .or(() -> planSuscripcionRepository.findByNombreIgnoreCase("PROFESIONAL"))
                .orElseGet(() -> new PlanSuscripcion(
                        "INTERMEDIO", 8, 1000, 5, true, false, new BigDecimal("19.00"), new BigDecimal("182.40")));
        intermedio.setNombre("INTERMEDIO");
        intermedio.setMaxUsuarios(8);
        intermedio.setMaxArticulos(1000);
        intermedio.setMaxAlmacenes(5);
        intermedio.setBackupsAutomaticos(true);
        intermedio.setReportesVozIa(false);
        intermedio.setPrecioMensual(new BigDecimal("19.00"));
        intermedio.setPrecioAnual(new BigDecimal("182.40"));
        intermedio.setModulos(java.util.Set.of(
                "CATALOGO", "INVENTARIOS", "PRODUCCION_BASICA",
                "DEMANDA_PEDIDOS", "MPS", "MOTOR_MRP", "PROVEEDORES", "REPORTES"));
        planSuscripcionRepository.save(intermedio);

        // 4. Asegurar Plan AVANZADO (migra ENTERPRISE si existía)
        PlanSuscripcion avanzado = planSuscripcionRepository.findByNombreIgnoreCase("AVANZADO")
                .or(() -> planSuscripcionRepository.findByNombreIgnoreCase("ENTERPRISE"))
                .orElseGet(() -> new PlanSuscripcion(
                        "AVANZADO", 20, 5000, 10, true, true, new BigDecimal("35.00"), new BigDecimal("336.00")));
        avanzado.setNombre("AVANZADO");
        avanzado.setMaxUsuarios(20);
        avanzado.setMaxArticulos(5000);
        avanzado.setMaxAlmacenes(10);
        avanzado.setBackupsAutomaticos(true);
        avanzado.setReportesVozIa(true);
        avanzado.setPrecioMensual(new BigDecimal("35.00"));
        avanzado.setPrecioAnual(new BigDecimal("336.00"));
        avanzado.setModulos(java.util.Set.of(
                "CATALOGO", "INVENTARIOS", "PRODUCCION_BASICA",
                "DEMANDA_PEDIDOS", "MPS", "MOTOR_MRP", "PROVEEDORES",
                "REPORTES", "NOTIFICACIONES", "REPORTES_IA"));
        planSuscripcionRepository.save(avanzado);

        // Asegurar Empresa 1 (DEFAULT)
        Empresa empresaDefault = empresaRepository.findById(1L).orElseGet(() -> {
            Optional<Empresa> byCode = empresaRepository.findByCodigoEmpresa("DEFAULT");
            if (byCode.isPresent()) {
                return byCode.get();
            }
            Empresa emp = new Empresa("DEFAULT", "Empresa Principal Demo", "demo", "MANUFACTURA", "1020304050");
            return empresaRepository.save(emp);
        });
        asegurarSuscripcionAvanzado(empresaDefault, avanzado);

        // Asegurar Empresa 2 (Tenant de pruebas de aislamiento)
        Empresa empresa2 = empresaRepository.findById(2L).orElseGet(() -> {
            Optional<Empresa> byCode = empresaRepository.findByCodigoEmpresa("DEMO-T2");
            if (byCode.isPresent()) {
                return byCode.get();
            }
            Empresa emp = new Empresa("DEMO-T2", "Empresa Dos Demo", "demo-t2", "MANUFACTURA", "2030405060");
            return empresaRepository.save(emp);
        });
        // Asegurar que todas las empresas en entorno local tengan plan AVANZADO activo
        empresaRepository.findAll().forEach(emp -> asegurarSuscripcionAvanzado(emp, avanzado));
    }

    private void asegurarSuscripcionAvanzado(Empresa empresa, PlanSuscripcion plan) {
        Optional<SuscripcionEmpresa> suscripcionOpt = suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(empresa.getId());
        if (suscripcionOpt.isEmpty()) {
            SuscripcionEmpresa suscripcion = new SuscripcionEmpresa(
                    empresa,
                    plan,
                    LocalDate.now().minusDays(1),
                    LocalDate.now().plusYears(10),
                    "ACTIVA",
                    "MENSUAL",
                    "SISTEMA",
                    BigDecimal.ZERO
            );
            suscripcionEmpresaRepository.save(suscripcion);
        } else {
            SuscripcionEmpresa s = suscripcionOpt.get();
            s.setPlan(plan);
            s.setEstado("ACTIVA");
            s.setFechaFin(LocalDate.now().plusYears(10));
            suscripcionEmpresaRepository.save(s);
        }
    }
}
