/**
 * Extrae las iniciales del usuario a partir de su nombre completo:
 * - Separa el nombre por espacios.
 * - Toma únicamente la primera letra de las dos primeras palabras.
 * - Las devuelve en mayúsculas (ej. "Administrador Sistema" -> "AS").
 * - Si solo hay una palabra, devuelve su primera letra (ej. "Admin" -> "A").
 * - Si el valor es nulo o vacío, devuelve "U" por defecto.
 */
export function getInitials(fullName?: string | null): string {
  if (!fullName || !fullName.trim()) {
    return 'U';
  }

  // Separar por uno o más espacios y omitir segmentos vacíos
  const words = fullName.trim().split(/\s+/).filter(Boolean);

  if (words.length === 0) {
    return 'U';
  }

  if (words.length === 1) {
    return words[0].charAt(0).toUpperCase();
  }

  // Primera letra de las dos primeras palabras
  const firstLetter = words[0].charAt(0);
  const secondLetter = words[1].charAt(0);

  return (firstLetter + secondLetter).toUpperCase();
}
