package bo.edu.uagrm.nexomrp.common.almacenamiento;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/** Guarda cada bucket como una carpeta bajo un directorio local (desarrollo y pruebas). */
public class AlmacenamientoLocal implements AlmacenamientoObjetos {

    private final Path raiz;

    public AlmacenamientoLocal(Path raiz) {
        this.raiz = raiz.toAbsolutePath().normalize();
    }

    @Override
    public void guardar(String bucket, String nombre, byte[] contenido, String tipoContenido) {
        Path destino = resolver(bucket, nombre);
        try {
            Files.createDirectories(destino.getParent());
            Files.write(destino, contenido);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar " + nombre, e);
        }
    }

    @Override
    public byte[] leer(String bucket, String nombre) {
        try {
            return Files.readAllBytes(resolver(bucket, nombre));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer " + nombre, e);
        }
    }

    @Override
    public List<ObjetoAlmacenado> listar(String bucket, String prefijo) {
        Path base = raiz.resolve(bucket);
        if (!Files.isDirectory(base)) {
            return List.of();
        }
        try (Stream<Path> archivos = Files.walk(base)) {
            return archivos.filter(Files::isRegularFile)
                    .map(ruta -> {
                        String nombre = base.relativize(ruta).toString().replace('\\', '/');
                        try {
                            return new ObjetoAlmacenado(nombre, Files.size(ruta),
                                    Files.getLastModifiedTime(ruta).toInstant());
                        } catch (IOException e) {
                            throw new UncheckedIOException(e);
                        }
                    })
                    .filter(objeto -> objeto.nombre().startsWith(prefijo))
                    .sorted((a, b) -> a.nombre().compareTo(b.nombre()))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo listar " + bucket, e);
        }
    }

    @Override
    public void eliminar(String bucket, String nombre) {
        try {
            Files.deleteIfExists(resolver(bucket, nombre));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo eliminar " + nombre, e);
        }
    }

    private Path resolver(String bucket, String nombre) {
        Path ruta = raiz.resolve(bucket).resolve(nombre).normalize();
        if (!ruta.startsWith(raiz.resolve(bucket))) {
            throw new IllegalArgumentException("Nombre de objeto inválido: " + nombre);
        }
        return ruta;
    }
}
