# Contribuir a NexoMRP

## Flujo de ramas

- `main`: versión estable y desplegada automáticamente en Google Cloud. No se usa para integrar trabajo incompleto.
- `staging-main`: integración compartida del sprint. Los colaboradores suben aquí sus cambios y GitHub ejecuta pruebas sin desplegar.
- `feature/sp-XX-descripcion`: una tarea del Sprint Backlog.
- `fix/descripcion`: correcciones puntuales.

Ejemplo: `feature/sp-03-autenticacion-jwt`.

## Antes de abrir un pull request

1. Actualiza tu rama desde `staging-main`.
2. Ejecuta `.\scripts\test-all.ps1`.
3. No subas `.env`, contraseñas, tokens, `node_modules`, `target` ni datos locales.
4. Describe la tarea del sprint, los cambios y cómo probarlos.
5. Mantén los cambios de backend dentro del paquete de su dominio.

Cuando `staging-main` está en verde y la revisión funcional termina, se integra en `main`. Ese merge es el que activa el despliegue de producción.

Los commits recomendados siguen un formato breve: `feat(auth): agregar inicio de sesión JWT`, `fix(users): validar correo único` o `docs: actualizar ejecución local`.
