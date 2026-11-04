package bo.edu.uagrm.nexomrp.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Un privilegio que ningún endpoint exige engaña a quien arma un rol: lo marca y no controla nada. Se llegaron a
 * sembrar 23 así (retirados en V44): esta prueba impide que vuelva a pasar.
 */
class PermisosConEfectoTest {

    private static final Path CODIGO = Path.of("src/main/java");

    @Test
    @DisplayName("Todo permiso del catálogo lo exige algún endpoint")
    void todoPermisoDelCatalogoTieneEfecto() throws IOException {
        String controladores;
        try (Stream<Path> archivos = Files.walk(CODIGO)) {
            controladores = archivos.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> !p.endsWith("RolBaseService.java"))
                    .map(PermisosConEfectoTest::leer)
                    .collect(Collectors.joining("\n"));
        }
        List<String> sinEfecto = RolBaseService.PERMISOS_CATALOGO.stream()
                .map(par -> par[0] + "_" + par[1])
                .filter(permiso -> !controladores.contains("PERMISO_" + permiso))
                .toList();
        assertThat(sinEfecto).as("permisos que no exige ningún endpoint").isEmpty();
    }

    private static String leer(Path archivo) {
        try {
            return Files.readString(archivo);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
