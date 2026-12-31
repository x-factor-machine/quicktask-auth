# quicktask-auth

[![CI](https://github.com/x-factor-machine/quicktask-auth/actions/workflows/ci.yml/badge.svg)](https://github.com/x-factor-machine/quicktask-auth/actions/workflows/ci.yml)

Microservicio [Quarkus](https://quarkus.io/) que **emite JWT firmados con RS256** para
[`quicktask`](https://github.com/x-factor-machine/quicktask). `quicktask` valida los tokens en su
middleware usando solo la **clave pública**; la clave privada vive únicamente en este servicio.

## Parte del circuito QuickTask GitOps

| Repo | Rol |
|---|---|
| [`quicktask`](https://github.com/x-factor-machine/quicktask) | Aplicación: API Go + MongoDB, valida JWT, `/health` y `/ready`. |
| **`quicktask-auth`** (este repo) | Emisor de JWT (Quarkus, client credentials, RS256). |
| [`helm-chart-generic-app`](https://github.com/x-factor-machine/helm-chart-generic-app) | Helm chart genérico y reutilizable (**cómo** se despliega). |
| [`gitops-app-values`](https://github.com/x-factor-machine/gitops-app-values) | Values por aplicación (**qué** se despliega). |
| [`gitops-argocd-apps`](https://github.com/x-factor-machine/gitops-argocd-apps) | App of Apps + ApplicationSet de Argo CD (**quién** reconcilia). |
| [`kind-gitops-utility-belt`](https://github.com/x-factor-machine/kind-gitops-utility-belt) | Bootstrap del cluster KIND, tutorial y sitio del proyecto. |

## Cómo funciona

```
Cliente ── POST /v1/auth/token {client_id, client_secret} ──▶ quicktask-auth
   ▲                                                         valida el cliente (bcrypt)
   └──────────── JWT RS256 (user_id, iss, aud, exp, kid) ◀───┘ firma con la clave PRIVADA

Cliente ── Authorization: Bearer <jwt> ──▶ quicktask  (middleware valida con la clave PÚBLICA)
```

Se usa **client credentials** y no usuarios de Mongo: `POST /v1/users` de `quicktask` está
protegido por JWT, así que atar el token a usuarios existentes crearía un ciclo
(token ⇒ usuario ⇒ token). Más detalle en [`context.md`](context.md).

## Endpoints

| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/v1/auth/token` | Emite un JWT (`grant_type=client_credentials`). |
| `GET` | `/.well-known/jwks.json` | Clave pública en formato JWKS. |
| `GET` | `/q/health/live` | Liveness. |
| `GET` | `/q/health/ready` | Readiness. |

Petición:

```bash
curl -s -X POST http://localhost:8080/v1/auth/token \
  -H 'Content-Type: application/json' \
  -d '{"grant_type":"client_credentials","client_id":"demo","client_secret":"<secret>"}'
```

Respuesta `200`:

```json
{ "access_token": "<jwt>", "token_type": "Bearer", "expires_in": 900 }
```

Errores (formato OAuth2): `400 invalid_request` (faltan campos), `400 unsupported_grant_type`,
`401 invalid_client` (credenciales inválidas, mismo mensaje para cliente inexistente o secret erróneo).

Claims del token: `user_id` (el que usa el middleware de `quicktask`), `sub`, `iss`, `aud`,
`iat`, `exp`. El header incluye `alg=RS256` y `kid`.

## Configuración

| Variable | Default | Descripción |
|---|---|---|
| `QUICKTASK_AUTH_PRIVATE_KEY_PATH` | `/keys/private.pem` | Clave privada RSA (PKCS#8 PEM) para firmar. La pública se deriva de ella. |
| `QUICKTASK_AUTH_ISSUER` | `http://quicktask-auth` | Claim `iss`. |
| `QUICKTASK_AUTH_AUDIENCE` | `quicktask` | Claim `aud`. |
| `QUICKTASK_AUTH_TOKEN_TTL` | `PT15M` | Vigencia (duración ISO-8601). |
| `QUICKTASK_AUTH_KEY_ID` | `quicktask-auth-1` | `kid` del token y del JWKS. |
| `QUICKTASK_AUTH_CLIENTS__<ID>__SECRET_HASH` | — | Hash **bcrypt** del secret del cliente `<ID>`. |
| `QUICKTASK_AUTH_CLIENTS__<ID>__USER_ID` | — | Valor del claim `user_id` para ese cliente. |

No hay clientes por defecto: mientras no se configure uno, toda petición de token se rechaza.
El servicio no arranca si no encuentra la clave privada.

## Correr en local

Requisitos: JDK 21, Docker (para la imagen).

```bash
# 1. Par de claves de desarrollo (no se versionan: *.pem está en .gitignore)
mkdir -p /tmp/keys && openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out /tmp/keys/private.pem

# 2. Hash bcrypt del secret de un cliente (ej. con htpasswd)
HASH=$(htpasswd -bnBC 10 "" 'my-secret' | tr -d ':\n' | sed 's/^\$2y/$2a/')

# 3. Modo dev
QUICKTASK_AUTH_PRIVATE_KEY_PATH=/tmp/keys/private.pem \
QUICKTASK_AUTH_CLIENTS__DEMO__SECRET_HASH="$HASH" \
QUICKTASK_AUTH_CLIENTS__DEMO__USER_ID=demo-service \
./mvnw quarkus:dev
```

## Tests

```bash
./mvnw verify
```

Los tests generan un par de claves RSA temporal en cada ejecución (no hay material criptográfico
versionado) y verifican que el token emitido se valida **solo con lo que publica el JWKS**.

## Imagen

```bash
docker build -t quicktask-auth:dev .
```

Build multi-stage (Maven + JDK 21 → runtime UBI OpenJDK 21), corre como usuario no root (185) en el puerto 8080.
La imagen no contiene claves: la privada se monta desde un Secret en `/keys/private.pem`.

## Despliegue en el circuito GitOps

Se despliega como una app más con el chart genérico: `apps/quicktask-auth/` en
[`gitops-app-values`](https://github.com/x-factor-machine/gitops-app-values). Las claves y el cliente
de demo los crea `make keys` en [`kind-gitops-utility-belt`](https://github.com/x-factor-machine/kind-gitops-utility-belt)
como Secrets del cluster (`quicktask-auth-keys`, `quicktask-auth-demo-client`); el Secret con la clave
pública (`quicktask-jwt-public`) es el que monta `quicktask`. Tutorial completo en el
[sitio del proyecto](https://x-factor-machine.github.io/kind-gitops-utility-belt/tutorial).

El servicio es **sin estado y sin base de datos**. Si en el futuro necesitara persistencia
(por ejemplo, registro de clientes dinámico o revocación de tokens), usaría el MongoDB del cluster
(`mongodb.quicktask.svc.cluster.local`) en lugar de introducir otro almacenamiento.

## Seguridad

- La clave privada y los hashes de clientes llegan por Secret; nada sensible en el repo.
- Verificación del secret en tiempo constante y hash ficticio para clientes desconocidos
  (no se filtra si el `client_id` existe por tiempos de respuesta).
- Tokens de vida corta (15 min por defecto). No hay refresh tokens ni revocación.
- Rotación de claves: cambiar `kid` + clave privada; el JWKS expone la clave vigente
  (una sola; soportar varias a la vez queda como evolución).
