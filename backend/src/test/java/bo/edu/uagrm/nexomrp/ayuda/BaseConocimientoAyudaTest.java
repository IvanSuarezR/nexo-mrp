package bo.edu.uagrm.nexomrp.ayuda;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import bo.edu.uagrm.nexomrp.ayuda.PerfilAyuda.Nivel;
import tools.jackson.databind.json.JsonMapper;

class BaseConocimientoAyudaTest {

    private static final Set<String> TODOS_LOS_MODULOS = Set.of("CATALOGO", "PRODUCCION_BASICA", "INVENTARIOS",
            "NOTIFICACIONES", "RESPALDOS", "DEMANDA_PEDIDOS", "PROVEEDORES", "MPS", "MOTOR_MRP", "REPORTES",
            "REPORTES_IA");

    private final BaseConocimientoAyuda base = new BaseConocimientoAyuda(JsonMapper.builder().build());

    @Test
    @DisplayName("Cada tema de la web y del celular responde sus propias preguntas de ejemplo")
    void cadaTemaRespondeSusPreguntas() {
        for (String canal : List.of(BaseConocimientoAyuda.WEB, BaseConocimientoAyuda.MOVIL)) {
            assertThat(base.temas(canal)).isNotEmpty();
            for (TemaAyuda tema : base.temas(canal)) {
                PerfilAyuda perfil = perfilQuePuede(tema);
                assertThat(perfil.puede(tema)).as("%s debería estar disponible", tema.id()).isTrue();
                for (String pregunta : tema.preguntas()) {
                    List<TemaAyuda> respuesta = base.buscar(pregunta, canal, perfil, 3);
                    assertThat(respuesta).as("«%s» (%s)", pregunta, canal).isNotEmpty();
                    assertThat(respuesta.getFirst().id()).as("«%s» (%s)", pregunta, canal).isEqualTo(tema.id());
                }
            }
        }
    }

    @Test
    @DisplayName("Los temas tienen identificador único, pasos y un alcance conocido")
    void temasBienFormados() {
        for (String canal : List.of(BaseConocimientoAyuda.WEB, BaseConocimientoAyuda.MOVIL)) {
            Set<String> ids = new HashSet<>();
            for (TemaAyuda tema : base.temas(canal)) {
                assertThat(ids.add(tema.id())).as("id repetido: %s", tema.id()).isTrue();
                assertThat(tema.pasos()).as(tema.id()).isNotEmpty();
                assertThat(tema.preguntas()).as(tema.id()).isNotEmpty();
                assertThat(tema.alcance()).isIn("empresa", "admin", "plataforma", "gestion", "todos");
            }
        }
    }

    @Test
    @DisplayName("Normaliza tildes y signos y reconoce palabras de la misma raíz")
    void normalizaYComparaRaices() {
        assertThat(BaseConocimientoAyuda.normalizar("¿Cómo registro una ENTRADA?")).isEqualTo("como registro una entrada");
        assertThat(BaseConocimientoAyuda.coinciden("registro", "registrar")).isTrue();
        assertThat(BaseConocimientoAyuda.coinciden("pedidos", "pedido")).isTrue();
        assertThat(BaseConocimientoAyuda.coinciden("pedido", "periodo")).isFalse();
        assertThat(BaseConocimientoAyuda.coinciden("mrp", "mps")).isFalse();
        // Dos palabras cortas del mismo largo no son la misma por compartir la raíz.
        assertThat(BaseConocimientoAyuda.coinciden("logo", "logs")).isFalse();
        assertThat(BaseConocimientoAyuda.coinciden("creo", "crear")).isTrue();
        assertThat(BaseConocimientoAyuda.coinciden("pago", "pagos")).isTrue();
    }

    @Test
    @DisplayName("Gana el tema que explica más palabras de la pregunta, no el de la palabra más común")
    void ganaLaCobertura() {
        PerfilAyuda admin = new PerfilAyuda(Nivel.ADMIN, Set.of("ADMINISTRADOR"), Set.of(), TODOS_LOS_MODULOS);
        assertThat(base.buscar("¿Cómo cambio el logo?", BaseConocimientoAyuda.WEB, admin, 3).getFirst().id())
                .isEqualTo("personalizar");
        assertThat(base.buscar("¿Cómo le cambio el rol a alguien?", BaseConocimientoAyuda.WEB, admin, 3).getFirst()
                .id()).isEqualTo("crear-rol");
        assertThat(base.buscar("¿Cómo registro un proveedor?", BaseConocimientoAyuda.MOVIL, admin, 3).getFirst().id())
                .isEqualTo("registrar-proveedor");
    }

    @Test
    @DisplayName("Lo de la plataforma es de otro lado para una empresa, y lo de las empresas para el Super Admin")
    void ambitoDeCadaNivel() {
        TemaAyuda aprobarPago = tema(BaseConocimientoAyuda.WEB, "sa-aprobar-pago");
        TemaAyuda crearUsuario = tema(BaseConocimientoAyuda.WEB, "crear-usuario");
        TemaAyuda modoOscuro = tema(BaseConocimientoAyuda.WEB, "modo-oscuro");
        PerfilAyuda admin = new PerfilAyuda(Nivel.ADMIN, Set.of("ADMINISTRADOR"), Set.of(), TODOS_LOS_MODULOS);
        PerfilAyuda superAdmin = new PerfilAyuda(Nivel.SUPER_ADMIN, Set.of("SUPER_ADMIN"), Set.of(), Set.of());
        assertThat(admin.esDeOtroAmbito(aprobarPago)).isTrue();
        assertThat(admin.esDeOtroAmbito(crearUsuario)).isFalse();
        assertThat(superAdmin.esDeOtroAmbito(crearUsuario)).isTrue();
        assertThat(superAdmin.esDeOtroAmbito(modoOscuro)).isFalse();
    }

    @Test
    @DisplayName("El perfil compara roles y permisos sin prefijos ni mayúsculas")
    void perfilSinPrefijos() {
        TemaAyuda movimiento = base.temas(BaseConocimientoAyuda.WEB).stream()
                .filter(t -> t.id().equals("registrar-movimiento")).findFirst().orElseThrow();
        PerfilAyuda almacenero = new PerfilAyuda(Nivel.USUARIO, Set.of("ALMACENERO"),
                Set.of("INVENTARIO_CREAR"), Set.of("INVENTARIOS"));
        PerfilAyuda sinPlan = new PerfilAyuda(Nivel.USUARIO, Set.of("ALMACENERO"),
                Set.of("INVENTARIO_CREAR"), Set.of("CATALOGO"));
        PerfilAyuda superAdmin = new PerfilAyuda(Nivel.SUPER_ADMIN, Set.of("SUPER_ADMIN"), Set.of(), Set.of());
        assertThat(almacenero.puede(movimiento)).isTrue();
        assertThat(sinPlan.bloqueo(movimiento)).isEqualTo(PerfilAyuda.Bloqueo.PLAN);
        assertThat(superAdmin.bloqueo(movimiento)).isEqualTo(PerfilAyuda.Bloqueo.NIVEL);
    }

    private TemaAyuda tema(String canal, String id) {
        return base.temas(canal).stream().filter(t -> t.id().equals(id)).findFirst().orElseThrow();
    }

    /** El perfil más pequeño que puede usar el tema: así cada pregunta compite con los temas de ese perfil. */
    private static PerfilAyuda perfilQuePuede(TemaAyuda tema) {
        return switch (tema.alcance()) {
            case "plataforma" -> new PerfilAyuda(Nivel.SUPER_ADMIN, Set.of("SUPER_ADMIN"), Set.of(), Set.of());
            case "admin", "gestion" -> new PerfilAyuda(Nivel.ADMIN, Set.of("ADMINISTRADOR"), Set.of(), TODOS_LOS_MODULOS);
            default -> new PerfilAyuda(Nivel.USUARIO, Set.of("ROL_DE_PRUEBA"),
                    tema.permisos() == null ? Set.of() : Set.copyOf(tema.permisos()), TODOS_LOS_MODULOS);
        };
    }
}
