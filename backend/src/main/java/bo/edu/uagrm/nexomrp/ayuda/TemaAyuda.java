package bo.edu.uagrm.nexomrp.ayuda;

import java.util.List;
import java.util.Set;

/**
 * Tarea del manual de usuario con sus pasos y quién puede hacerla.
 *
 * @param ruta      pantalla de la web que abre el botón de la respuesta (null si no hay una).
 * @param pantalla  pantalla de la app móvil (solo en los temas del celular).
 * @param enLaWeb   en el celular, la tarea se hace en la web.
 * @param alcance   empresa (cualquier usuario de una empresa), admin (Admin de la empresa), plataforma
 *                  (Super Admin), gestion (Admin o Super Admin) o todos.
 * @param permisos  permisos que exige la API para hacerla (el Admin los tiene todos).
 * @param modulo    módulo del plan que la habilita.
 */
public record TemaAyuda(
        String id,
        String titulo,
        List<String> preguntas,
        Set<String> claves,
        List<String> pasos,
        String ruta,
        String pantalla,
        boolean enLaWeb,
        boolean vinetas,
        boolean sugerido,
        String alcance,
        List<String> permisos,
        String modulo) {
}
