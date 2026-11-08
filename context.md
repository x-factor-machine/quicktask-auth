# Contexto — quicktask-auth

## Qué es y por qué existe

`quicktask` protege `POST /v1/users` con JWT. Originalmente validaba con un `JWT_SECRET`
simétrico (HS256) compartido con quien emitía el token. Este servicio separa los roles:
**emite** tokens con una clave privada RSA; `quicktask` solo **valida** con la clave pública.

## Decisiones

- **RS256 en vez de HS256**: el validador no necesita ningún secreto capaz de firmar tokens.
- **Client credentials, sin Mongo**: `POST /v1/users` requiere token, así que un token que dependa de
  usuarios ya creados en Mongo no se podría obtener en un sistema vacío. Los clientes se declaran por
  configuración (hash bcrypt + `user_id`). Además evita acoplar este servicio al esquema de `quicktask`.
  Trade-off: no hay login de usuarios finales; sería una evolución una vez exista un bootstrap de usuarios.
- **Clave pública derivada de la privada**: un solo archivo montado; el JWKS siempre es consistente
  con lo que firma el servicio (test `issuesTokenSignedWithPublishedKeyAndExpectedClaims`).
- **Fail-fast**: `KeyMaterial` es `@Startup`; sin clave válida el pod no queda Ready.
- **Config por variables de entorno**: `QUICKTASK_AUTH_CLIENTS__<ID>__...` encaja con Secrets/ConfigMaps
  del Helm chart genérico, sin cambios en el chart.
- **Sin base de datos**: servicio sin estado, escalable horizontalmente.

## Rol en el circuito GitOps

Se despliega como una app más: `gitops-app-values/apps/quicktask-auth/` con el chart genérico, imagen
`quicktask-auth:dev` cargada con `kind load`, probes en `/q/health/live` y `/q/health/ready`.
El utility-belt genera el par de claves de la demo y crea los Secrets (nada de claves en Git).

## Estructura

```
src/main/java/io/github/slashispy/quicktaskauth/
├── api/      TokenResource (POST /v1/auth/token), JwksResource (/.well-known/jwks.json)
├── config/   AuthConfig (@ConfigMapping quicktask.auth.*)
├── model/    TokenRequest, TokenResponse, ErrorResponse
└── service/  ClientRegistry (bcrypt), TokenService (firma), KeyMaterial (clave)
```
