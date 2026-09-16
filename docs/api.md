# API inicial

Base local: `http://localhost:8080`

## Endpoints públicos

- `POST /api/auth/login`: recibe correo y contraseña, devuelve JWT y usuario.
- `GET /api/system/info`: comprueba que la API está disponible.
- `GET /actuator/health`: estado técnico para contenedores y monitoreo.

Ejemplo de inicio de sesión:

```json
{
  "email": "admin@nexomrp.local",
  "password": "Admin123!"
}
```

## Endpoints autenticados

- `GET /api/auth/me`: datos del usuario del token.
- `GET /api/users`: lista de usuarios, solo administrador.
- `POST /api/users`: crea un usuario, solo administrador.
- `PUT /api/users/{id}`: cambia nombre, rol y estado, solo administrador.

Los endpoints protegidos reciben `Authorization: Bearer <token>`.

