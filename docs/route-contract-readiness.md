# Gateway route contract

The prefixes below include the exact path and its descendants. Gateway keeps the
incoming path and query intact. Upstream origins are assembled from each service's
scheme, host, and port in `.env`.

| Service | Routes in the example configuration | Default example origin |
| --- | --- | --- |
| Auth | `/api/v1/auth` | `http://auth:8080` |
| Auth JWKS | Exact `/.well-known/jwks.json` for GET and HEAD | `http://auth:8080` |
| User | `/api/v1/users`, `/api/v1/coaches`, `/api/v1/admin`, `/api/v1/program-catalog` | `http://user:8081` |
| Storage | `/api/v1/files` | `http://storage:8083` |
| Notification | `/api/v1/notification` | `http://notification:8085` |
| Order | `/api/v1/orders` | `http://order:8086` |
| API Gateway | `/actuator/health`, `/actuator/info` | Served locally |

For deployments where the reverse proxy forwards only `/api/v1/` to Gateway,
add an exact match for `/.well-known/jwks.json` at the proxy as well. Services
that validate JWTs use their configured JWKS origin. The old synthetic route,
internal service paths and Storage media paths are outside the routing table.
Requests with dot segments or encoded separators in routed paths return `404`.

Notification serves `GET /api/v1/notification/notifications`,
`GET /api/v1/notification/notifications/unread-count`, and
`PATCH /api/v1/notification/notifications/{id}/read` when the upstream enables
`NOTIFICATION_IN_APP_ENABLED`. Gateway forwards the original path and bearer
token. Notification verifies the JWT and authorizes access to the user's
notifications. Notification's `/actuator/**` endpoints sit outside its Gateway prefix.

Order serves `GET /api/v1/orders`, `GET /api/v1/orders/{order_id}`, and
`POST /api/v1/orders/{order_id}/fake-payment`. Gateway forwards the path,
query parameters, and bearer token intact.

The User route covers the complete `/api/v1/admin` prefix, including
`GET /api/v1/admin/dashboard` and existing coach administration endpoints.
User remains responsible for authorization.

The User service also serves the program catalogue: `GET /api/v1/program-catalog/exercises`,
`GET /api/v1/program-catalog/foods`, and `GET /api/v1/program-catalog/supplements`.
It registers these endpoints only when `app.dynamic-program.enabled` is true;
Gateway forwards the path, query parameters, and bearer token intact.
