package bo.edu.uagrm.nexomrp.common.almacenamiento;

import java.time.Instant;
import java.util.List;

/**
 * Archivos de la bitácora (HU-50) y de los respaldos (HU-53). En desarrollo y pruebas se guardan en
 * disco; en producción, en buckets de Google Cloud Storage.
 */
public interface AlmacenamientoObjetos {

    void guardar(String bucket, String nombre, byte[] contenido, String tipoContenido);

    byte[] leer(String bucket, String nombre);

    /** Objetos cuyo nombre empieza con el prefijo, ordenados por nombre. */
    List<ObjetoAlmacenado> listar(String bucket, String prefijo);

    void eliminar(String bucket, String nombre);

    record ObjetoAlmacenado(String nombre, long tamano, Instant actualizado) {
    }
}
