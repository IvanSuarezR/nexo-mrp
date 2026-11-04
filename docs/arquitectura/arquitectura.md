# Arquitectura de NexoMRP

## Decisión inicial

NexoMRP utiliza un monolito modular con una aplicación web separada. Esta forma permite entregar los módulos del semestre con transacciones consistentes y un despliegue sencillo, mientras conserva límites claros para una futura separación de servicios.

```text
Angular 22
    │ HTTPS y JSON
    ▼
Spring Boot 4
    ├── auth          autenticación y tokens
    ├── user          cuentas y roles
    ├── product       artículos y BOM
    ├── inventory     almacenes y movimientos
    ├── demand        pedidos y MPS
    ├── mrp           cálculo de requerimientos
    ├── purchasing    proveedores y compras
    └── production    órdenes de producción
    │
    ▼
PostgreSQL + Flyway (17 en producción, 18 en local)
```

Los paquetes de negocio deben contener su controlador, servicio, modelo, repositorio y DTO. Un módulo puede utilizar servicios públicos de otro módulo, pero no debe acceder directamente a sus tablas o repositorios.

## Seguridad

- Contraseñas almacenadas únicamente como hashes BCrypt.
- Tokens JWT firmados con HMAC SHA-256 y expiración configurable.
- Acceso autorizado mediante roles de negocio.
- Secretos suministrados mediante variables de entorno.
- La cuenta inicial es solamente para desarrollo y debe modificarse en otros entornos.

## Perfiles de ejecución

- `local`: H2 persistente, consola de desarrollo y creación automática del esquema.
- `test`: H2 en memoria, datos aislados y pruebas automatizadas.
- `postgres`: PostgreSQL, migraciones Flyway y validación estricta del esquema.

## Evolución prevista

El pronóstico de demanda puede incorporarse después como un servicio Python/FastAPI, y la aplicación móvil Flutter consumirá la misma API protegida. Estas piezas se añaden cuando su sprint lo requiera; no son dependencias de la base actual.

