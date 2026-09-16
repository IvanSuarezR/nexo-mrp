# Contribuir a NexoMRP

## Flujo de ramas

- `main`: versión estable y demostrable.
- `develop`: integración del sprint.
- `feature/sp-XX-descripcion`: una tarea del Sprint Backlog.
- `fix/descripcion`: correcciones puntuales.

Ejemplo: `feature/sp-03-autenticacion-jwt`.

## Antes de abrir un pull request

1. Actualiza tu rama desde `develop`.
2. Ejecuta `.\scripts\test-all.ps1`.
3. No subas `.env`, contraseñas, tokens, `node_modules`, `target` ni datos locales.
4. Describe la tarea del sprint, los cambios y cómo probarlos.
5. Mantén los cambios de backend dentro del paquete de su dominio.

Los commits recomendados siguen un formato breve: `feat(auth): agregar inicio de sesión JWT`, `fix(users): validar correo único` o `docs: actualizar ejecución local`.

