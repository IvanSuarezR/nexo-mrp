package bo.edu.uagrm.nexomrp.saas.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.ClasificacionAbc;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.demand.EstadoPedido;
import bo.edu.uagrm.nexomrp.demand.PedidoCliente;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteDetalle;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteRepository;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.Stock;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.saas.model.Empresa;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
import bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

@Component
@Profile({"test", "local"})
public class SaasDataInitializer implements ApplicationRunner {

    private final EmpresaRepository empresaRepository;
    private final PlanSuscripcionRepository planSuscripcionRepository;
    private final SuscripcionEmpresaRepository suscripcionEmpresaRepository;
    private final ArticuloRepository articuloRepository;
    private final UnidadMedidaRepository unidadMedidaRepository;
    private final AlmacenRepository almacenRepository;
    private final StockRepository stockRepository;
    private final PedidoClienteRepository pedidoClienteRepository;
    private final bo.edu.uagrm.nexomrp.security.UsuarioRepository usuarioRepository;
    private final bo.edu.uagrm.nexomrp.security.RolRepository rolRepository;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    private final org.springframework.core.env.Environment environment;

    public SaasDataInitializer(
            EmpresaRepository empresaRepository,
            PlanSuscripcionRepository planSuscripcionRepository,
            SuscripcionEmpresaRepository suscripcionEmpresaRepository,
            ArticuloRepository articuloRepository,
            UnidadMedidaRepository unidadMedidaRepository,
            AlmacenRepository almacenRepository,
            StockRepository stockRepository,
            PedidoClienteRepository pedidoClienteRepository,
            bo.edu.uagrm.nexomrp.security.UsuarioRepository usuarioRepository,
            bo.edu.uagrm.nexomrp.security.RolRepository rolRepository,
            org.springframework.security.crypto.password.PasswordEncoder passwordEncoder,
            org.springframework.core.env.Environment environment) {
        this.empresaRepository = empresaRepository;
        this.planSuscripcionRepository = planSuscripcionRepository;
        this.suscripcionEmpresaRepository = suscripcionEmpresaRepository;
        this.articuloRepository = articuloRepository;
        this.unidadMedidaRepository = unidadMedidaRepository;
        this.almacenRepository = almacenRepository;
        this.stockRepository = stockRepository;
        this.pedidoClienteRepository = pedidoClienteRepository;
        this.usuarioRepository = usuarioRepository;
        this.rolRepository = rolRepository;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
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

        // Sembrar datos fabriles demo para la empresa principal solo en entornos que no sean test
        boolean isTest = java.util.Arrays.asList(environment.getActiveProfiles()).contains("test");
        if (!isTest) {
            asegurarDatosFabrilesDemo(empresaDefault);

            // Asegurar cuenta de Administrador de Inquilino Demo en local
            bo.edu.uagrm.nexomrp.security.Rol rolAdmin = rolRepository.findByNombreIgnoreCase("ADMINISTRADOR")
                    .orElseGet(() -> rolRepository.save(new bo.edu.uagrm.nexomrp.security.Rol("ADMINISTRADOR")));

            String emailAdmin = "admin@nexomrp.local";
            bo.edu.uagrm.nexomrp.security.Usuario adminTenant = usuarioRepository.findByEmailIgnoreCase(emailAdmin)
                    .orElseGet(() -> new bo.edu.uagrm.nexomrp.security.Usuario("Admin", "Inquilino", emailAdmin, passwordEncoder.encode("Admin123!")));
            adminTenant.setEmpresaId(empresaDefault.getId());
            adminTenant.setPasswordHash(passwordEncoder.encode("Admin123!"));
            adminTenant.setActivo(true);
            adminTenant.setRoles(new java.util.HashSet<>(java.util.List.of(rolAdmin)));
            usuarioRepository.save(adminTenant);

            usuarioRepository.findByEmailIgnoreCase("brunohidalgo763@gmail.com").ifPresent(user -> {
                user.setEmpresaId(empresaDefault.getId());
                user.setPasswordHash(passwordEncoder.encode("Admin123!"));
                user.setActivo(true);
                user.setRoles(new java.util.HashSet<>(java.util.List.of(rolAdmin)));
                usuarioRepository.save(user);
            });
        }
    }

    private void asegurarDatosFabrilesDemo(Empresa empresa) {
        TenantContext.set(empresa.getId(), false);
        try {
            if (articuloRepository.count() > 0) {
                return;
            }

            // 1. Unidades de Medida
            UnidadMedida und = unidadMedidaRepository.findAll().stream()
                    .filter(u -> "und".equalsIgnoreCase(u.getSimbolo()) || "PZA".equalsIgnoreCase(u.getSimbolo()))
                    .findFirst()
                    .orElseGet(() -> unidadMedidaRepository.save(new UnidadMedida("Unidad", "und")));

            UnidadMedida kg = unidadMedidaRepository.findAll().stream()
                    .filter(u -> "kg".equalsIgnoreCase(u.getSimbolo()))
                    .findFirst()
                    .orElseGet(() -> unidadMedidaRepository.save(new UnidadMedida("Kilogramo", "kg")));

            UnidadMedida m = unidadMedidaRepository.findAll().stream()
                    .filter(u -> "m".equalsIgnoreCase(u.getSimbolo()))
                    .findFirst()
                    .orElseGet(() -> unidadMedidaRepository.save(new UnidadMedida("Metro", "m")));

            // 2. Almacenes
            Almacen almacen = almacenRepository.findAll().stream()
                    .findFirst()
                    .orElseGet(() -> {
                        Almacen alm = new Almacen("Almacén Central Planta");
                        alm.setActivo(true);
                        return almacenRepository.save(alm);
                    });

            // 3. Artículos
            Articulo pt1 = new Articulo(und, "PT-SILLA-01", "Silla Ergonómica Ejecutiva", TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 4, new BigDecimal("120.00"));
            pt1.setClasificacionAbc(ClasificacionAbc.A);
            pt1.setLowLevelCode(0);
            pt1 = articuloRepository.save(pt1);

            Articulo pt2 = new Articulo(und, "PT-MESA-02", "Mesa de Reuniones Fabril", TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 6, new BigDecimal("250.00"));
            pt2.setClasificacionAbc(ClasificacionAbc.A);
            pt2.setLowLevelCode(0);
            pt2 = articuloRepository.save(pt2);

            Articulo se1 = new Articulo(und, "SE-ESTR-01", "Estructura Metálica Base", TipoArticulo.SUBENSAMBLE, OrigenArticulo.FABRICADO, 3, new BigDecimal("45.00"));
            se1.setClasificacionAbc(ClasificacionAbc.B);
            se1.setLowLevelCode(1);
            se1 = articuloRepository.save(se1);

            Articulo mp1 = new Articulo(m, "MP-MAD-01", "Madera Pino Tratada 2x2", TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 5, new BigDecimal("15.50"));
            mp1.setClasificacionAbc(ClasificacionAbc.B);
            mp1.setLowLevelCode(2);
            mp1 = articuloRepository.save(mp1);

            Articulo mp2 = new Articulo(kg, "MP-ACERO-01", "Tubo de Acero Laminado", TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 8, new BigDecimal("28.00"));
            mp2.setClasificacionAbc(ClasificacionAbc.A);
            mp2.setLowLevelCode(2);
            mp2 = articuloRepository.save(mp2);

            Articulo sum1 = new Articulo(und, "SUM-TORN-01", "Tornillos Autoperforantes 1/2", TipoArticulo.COMPONENTE, OrigenArticulo.COMPRADO, 2, new BigDecimal("0.25"));
            sum1.setClasificacionAbc(ClasificacionAbc.C);
            sum1.setLowLevelCode(2);
            sum1 = articuloRepository.save(sum1);

            // 4. Stock Físico
            Stock st1 = new Stock(pt1, almacen);
            st1.setCantidadDisponible(new BigDecimal("35.00"));
            stockRepository.save(st1);

            Stock st2 = new Stock(pt2, almacen);
            st2.setCantidadDisponible(new BigDecimal("12.00"));
            stockRepository.save(st2);

            Stock st3 = new Stock(se1, almacen);
            st3.setCantidadDisponible(new BigDecimal("25.00"));
            stockRepository.save(st3);

            Stock st4 = new Stock(mp1, almacen);
            st4.setCantidadDisponible(new BigDecimal("140.00"));
            stockRepository.save(st4);

            Stock st5 = new Stock(mp2, almacen);
            st5.setCantidadDisponible(new BigDecimal("80.00"));
            stockRepository.save(st5);

            Stock st6 = new Stock(sum1, almacen);
            st6.setCantidadDisponible(new BigDecimal("500.00"));
            stockRepository.save(st6);

            // 5. Pedidos de Clientes
            PedidoCliente ped1 = new PedidoCliente("PED-2026-001", "Distribuidora Andina SRL", LocalDate.now().plusDays(10));
            ped1.setEstado(EstadoPedido.CONFIRMADO);
            ped1.addDetalle(new PedidoClienteDetalle(pt1, new BigDecimal("20.00")));
            pedidoClienteRepository.save(ped1);

            PedidoCliente ped2 = new PedidoCliente("PED-2026-002", "Muebles del Valle Corp", LocalDate.now().plusDays(15));
            ped2.setEstado(EstadoPedido.EN_PRODUCCION);
            ped2.addDetalle(new PedidoClienteDetalle(pt2, new BigDecimal("8.00")));
            pedidoClienteRepository.save(ped2);

            PedidoCliente ped3 = new PedidoCliente("PED-2026-003", "Constructora Santa Cruz", LocalDate.now().plusDays(25));
            ped3.setEstado(EstadoPedido.CONFIRMADO);
            ped3.addDetalle(new PedidoClienteDetalle(pt1, new BigDecimal("15.00")));
            pedidoClienteRepository.save(ped3);

        } finally {
            TenantContext.clear();
        }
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
