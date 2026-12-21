# Pastelería Mil Sabores — Backend (Spring Boot)

Dos microservicios REST que reemplazan al `localStorage` del front:

| Servicio | Puerto | Responsabilidad | Tablas |
|---|---|---|---|
| `usuarios` | 8082 | Login con JWT, renovación de sesión, registro, perfil y mantenedor de usuarios | `Usuario`, `Refresh_Token` |
| `productos` | 8081 | Catálogo, categorías, cupones y boletas (checkout) | `Categoria`, `Producto`, `Boleta`, `Detalle_Boleta` |

Modelo de datos (propuesta del caso): `USUARIO ⇢ BOLETA → DETALLE_BOLETA ← PRODUCTO ← CATEGORIA`.
La relación USUARIO–BOLETA es opcional (un invitado puede comprar) y cruza microservicios, así que se guarda
como `Boleta.runCliente` (clave lógica), sin clave foránea física: cada servicio es dueño de su base de datos.

Stack: Java 21 · Spring Boot 4.2 · Spring Security · Spring Data JPA · Bean Validation · springdoc-openapi 3.2
(Swagger) · JJWT 0.13 · H2 (desarrollo) / MySQL 8.4 (Docker) / Oracle (perfil `oracle`).

## Ejecutar en local (sin instalar base de datos)

Requisitos: JDK 21 o superior. Maven no es necesario (se usa el wrapper incluido).

```bash
# Definir el secreto JWT (mínimo 32 bytes en Base64). Ejemplo:
#   Linux/macOS:  export JWT_SECRET="$(openssl rand -base64 48)"
#   Windows PS:   $env:JWT_SECRET=[Convert]::ToBase64String((1..48|%{Get-Random -Max 256}))
# Para ver las cuentas y el catálogo de demostración, activar también:
#   Linux/macOS:  export CARGAR_DATOS_INICIALES=true
#   Windows PS:   $env:CARGAR_DATOS_INICIALES="true"

# Terminal 1
cd usuarios
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run

# Terminal 2
cd productos
./mvnw spring-boot:run
```

- El arranque **falla si `JWT_SECRET` no está definido** (ya no hay secreto por defecto en el código).
- Las cuentas y el catálogo de demostración **están desactivados por defecto** (`CARGAR_DATOS_INICIALES=false`);
  actívalos solo en entornos de desarrollo/pruebas.
- **Swagger y consola H2 están cerrados por defecto** (`DOCS_HABILITADO=false`). Para verlos en local,
  arranca con `DOCS_HABILITADO=true`:
  - Swagger productos: http://localhost:8081/swagger-ui.html
  - Swagger usuarios: http://localhost:8082/swagger-ui.html
  - Consola H2 (para mostrar las tablas en clase): además de `DOCS_HABILITADO=true`, definir `H2_CONSOLE=true`
    y abrir `/h2-console` (JDBC URL `jdbc:h2:mem:productosdb` o `jdbc:h2:mem:usuariosdb`, usuario `sa`).
- La base H2 vive en memoria: al reiniciar se pierden las boletas (usar Docker/MySQL para persistir).

## Ejecutar con Docker + MySQL

```bash
cp .env.example .env          # completar JWT_SECRET, MYSQL_ROOT_PASSWORD y MYSQL_PASSWORD
docker compose up --build
```

`mysql/init.sql` crea una base por microservicio (`milsabores_productos`, `milsabores_usuarios`).

## Pruebas

```bash
cd usuarios && ./mvnw test     # 19 pruebas: JWT, RUN, flujo login/refresh/logout, roles
cd productos && ./mvnw test    # 21 pruebas: reglas de descuento, boletas, seguridad por rol
```

## Cuentas de prueba

| Rol | Correo | Contraseña | Observación |
|---|---|---|---|
| Administrador | jorgesoto@gmail.com | admin1 | Acceso total |
| Vendedor | vendedor@duoc.cl | vende1 | Solo ve productos y órdenes (lectura) |
| Cliente | cliente@gmail.com | cliente1 | Solo tienda |
| Cliente 50+ | rosa@gmail.com | rosa50 | Recibe 50 % de descuento (RF-02) |

Cupón: `FELICES50` (10 %). Los descuentos no se acumulan: se aplica el mayor.

## Endpoints (`/api/v1`)

| Método | Ruta | Acceso |
|---|---|---|
| POST | `/auth/login` | Público. Devuelve JWT + cookie `ms_refresh` |
| POST | `/auth/refresh` | Cookie `ms_refresh`. Rota la cookie y entrega un JWT nuevo |
| POST | `/auth/logout` | Cookie `ms_refresh`. Revoca la sesión |
| POST | `/usuarios/registro` | Público (rol siempre CLIENTE) |
| GET / PUT | `/usuarios/me` | Cualquier usuario autenticado |
| GET / POST | `/usuarios` | ADMINISTRADOR |
| GET / PUT / DELETE | `/usuarios/{run}` | ADMINISTRADOR |
| GET | `/productos`, `/productos/{id}`, `/productos/por-ids`, `/productos/ofertas` | Público |
| GET | `/productos/criticos` | ADMINISTRADOR |
| POST / PUT / DELETE | `/productos[/{id}]` | ADMINISTRADOR |
| GET | `/categorias[/{id}]` | Público |
| POST / PUT / DELETE | `/categorias[/{id}]` | ADMINISTRADOR |
| GET | `/cupones/{codigo}` | Público |
| POST | `/boletas` | Público (invitado) o con JWT (queda asociada al RUN del token) |
| GET | `/boletas?estado=&run=&pagina=&tamanoPagina=` | ADMINISTRADOR, VENDEDOR |
| GET | `/boletas/{codigo}` | Invitado: con el código UUID. Cliente: solo el dueño o el personal |

Errores: `{ "codigo": "...", "mensaje": "...", "errores": { "campo": "detalle" } }` con códigos
`VALIDACION` y `CUERPO_INVALIDO` (400), `NO_AUTENTICADO`, `TOKEN_INVALIDO`, `CREDENCIALES_INVALIDAS` y
`SESION_REVOCADA` (401), `ACCESO_DENEGADO` (403), `NO_ENCONTRADO` (404), `CONFLICTO` (409),
`DEMASIADOS_INTENTOS` (429) y `ERROR_INTERNO` (500).

## Seguridad

- **JWT de acceso** (HS256, 5 min) con `sub`=RUN, `rol`, `email`, `nombre` y `mayor50`. Ambos servicios
  comparten el secreto `JWT_SECRET` y verifican el token localmente (sin llamarse entre sí).
- **Token de renovación**: 256 bits aleatorios en cookie `HttpOnly`, `SameSite=Strict`, `Path=/api/v1/auth`
  (y `Secure` por defecto; en desarrollo sobre HTTP usar `COOKIE_SEGURA=false`). En la base solo se guarda su hash SHA-256; cada uso lo rota y, si
  llega uno ya revocado, se revocan todas las sesiones del usuario (detección de robo).
- **Revocación del token de acceso**: el JWT de acceso **no** está en una denylist (diseño stateless). Logout y
  cambio de contraseña revocan el token de renovación al instante; el access token deja de aceptarse a los ≤5 min
  (su TTL). Esa es la **ventana de exposición aceptada**. Si en el futuro se requiere corte inmediato, añadir una
  denylist por `jti` en una caché compartida (Redis) consultada por ambos servicios.
- Contraseñas con BCrypt; mensaje de error genérico en el login. El freno por fuerza bruta (5 fallos → 5 min)
  **solo aplica a intentos fallidos**: la contraseña correcta del dueño siempre entra, así que un tercero no
  puede bloquear una cuenta conociendo su correo (sin DoS de cuenta).
- **Política de contraseñas**: entre 12 y 128 caracteres, combinando letras y números (validado en el DTO
  `UsuarioRequestDTO` y alineado con el front).
- Autorización por rol en `SecurityConfig` de cada servicio (el front solo oculta opciones).
- El precio, el descuento y el RUN de la boleta los decide el servidor; el stock se descuenta con bloqueo
  pesimista (`SELECT ... FOR UPDATE`) solo si el pago se aprueba.
- CORS con lista blanca (`CORS_ORIGENES`), errores sin detalles internos y secretos solo por variables de entorno.
- **Cabeceras de seguridad** en ambas APIs: `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`,
  `Referrer-Policy: no-referrer`, `Strict-Transport-Security` y `Content-Security-Policy` restrictiva.
- Swagger/OpenAPI y consola H2 **cerrados por defecto** (`DOCS_HABILITADO=false`); solo se exponen en desarrollo.

### Riesgo residual aceptado
- **Boleta de invitado por UUID**: la boleta de un invitado (`runCliente` nulo) se consulta en
  `GET /api/v1/boletas/{codigo}` con el código UUIDv4 (enlace de confirmación). Quien tenga el enlace ve el
  detalle y datos de contacto de esa boleta. El UUID no es adivinable y la boleta de un cliente registrado solo
  la ve su dueño o el personal; el riesgo es la fuga del enlace (logs, historial, `Referer`). Para endurecer:
  caducidad del enlace o token de un solo uso en la confirmación. No se implementa ahora por bajo impacto.

## Decisiones

- **Esquema de base de datos (B3):** `spring.jpa.hibernate.ddl-auto` es configurable con `DDL_AUTO`. En
  desarrollo/demo (H2 y el perfil `mysql` de Docker) se usa `update`, porque no hay migraciones y el esquema se
  crea al arrancar. En **producción** definir `DDL_AUTO=validate` (o `none`) y aplicar **migraciones
  versionadas** (Flyway/Liquibase): `update` altera el esquema sin control y puede causar *drift*.
- Microservicios con una base por servicio; el código de seguridad se repite a propósito en cada uno para
  que sean independientes (cada uno puede desplegarse solo).
- IDs de texto (`TC001`, slugs de categoría) para mantener compatibilidad con el front.
- `Detalle_Boleta` guarda una copia del nombre y del precio cobrado: la boleta histórica no cambia si cambia el
  catálogo. Por lo mismo, un producto con ventas no se puede eliminar (409).
