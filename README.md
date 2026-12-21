# CafeUni

Pedidos para la cafetería universitaria: los estudiantes piden antes de salir de clase y recogen en el campus, sin hacer cola. Desde un panel de administración, el equipo de la cafetería gestiona la carta, el menú del día y los pedidos.

**[Abrir la app](https://cafeteria-universitaria.onrender.com/)** · **[Ver en el portafolio](https://zackallcca.dev/proyectos/cafeuni)**

> La app está alojada en el plan gratuito de Render: si nadie la usó en un rato, la primera carga puede tardar unos 30 segundos.

<p>
  <img src="docs/capturas/app-inicio.webp" alt="Inicio de la app para estudiantes" width="240" />
  &nbsp;
  <img src="docs/capturas/app-seguimiento.webp" alt="Seguimiento de un pedido" width="240" />
</p>

<img src="docs/capturas/panel.webp" alt="Dashboard del panel de administración" width="720" />

## Qué hace

**Para estudiantes**

- Ver la carta por categorías y el menú del día con sus platos.
- Armar el pedido en un carrito y confirmarlo.
- Seguir el pedido con un link propio: Confirmado → En preparación → Listo para recoger → Entregado.

**Para la cafetería** (panel en `/gestion-interna`)

- Crear, editar y quitar productos con su foto. Las fotos se redimensionan y se guardan en **WebP** para que carguen rápido.
- Publicar el menú del día y cambiar sus precios.
- Ver los pedidos entrantes y avanzarlos de estado.
- Dashboard con pedidos del día, platos más pedidos (hoy y en la semana) y visitas de los últimos 7 días por dispositivo.
- Descargar los reportes de ventas en **Excel**.

**Seguridad**

- Panel protegido con **Spring Security**.
- Inicio de sesión **protegido contra intentos repetidos**: tras 2 intentos fallidos, el acceso se bloquea 30 segundos.
- Las visitas de bots y monitores de uptime no se cuentan en las estadísticas.

## Stack

| Capa | Tecnología |
|---|---|
| Backend | Java 21 · Spring Boot 4 (Web MVC, Data JPA, Security, Validation, Actuator) |
| Vistas | Thymeleaf · HTML · CSS |
| Base de datos | PostgreSQL |
| Imágenes | Supabase Storage · Thumbnailator · WebP ImageIO |
| Reportes | Apache POI (Excel) |
| Pruebas | JUnit · Spring Boot Test |
| Despliegue | Docker · Render |
| Diseño | Figma |

El código sigue capas clásicas: `controler` (rutas) → `service` (lógica) → `repository` (Spring Data JPA) → `model` (entidades).

## Correrlo en tu computadora

Necesitas **Java 21** y **PostgreSQL** con una base de datos llamada `cafeteria`.

```bash
# 1. Configuración local (este archivo no se sube a git)
cp application-local.properties.example application-local.properties
#    → completa el usuario y la contraseña de PostgreSQL, y la contraseña del panel

# 2. Arrancar
./mvnw spring-boot:run
```

La app queda en http://localhost:8080 y el panel en http://localhost:8080/gestion-interna/login.

Sin las variables de Supabase, las fotos se guardan en el disco local.

### Con Docker

```bash
docker build -t cafeuni .
docker run -p 8080:8080 \
  -e DB_HOST=host.docker.internal -e DB_USERNAME=postgres -e DB_PASSWORD=... \
  -e ADMIN_PASSWORD=... \
  cafeuni
```

### Variables de entorno

| Variable | Para qué | Por defecto |
|---|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | Conexión a PostgreSQL | `localhost`, `5432`, `cafeteria` |
| `DB_USERNAME`, `DB_PASSWORD` | Credenciales de la base de datos | `postgres`, — |
| `ADMIN_USERNAME`, `ADMIN_PASSWORD` | Acceso al panel | `admin`, — |
| `SUPABASE_URL`, `SUPABASE_SERVICE_KEY`, `SUPABASE_BUCKET` | Guardar las fotos en Supabase Storage | — , — , `productos` |
| `CAFETERIA_SEDE`, `CAFETERIA_UBICACION`, `CAFETERIA_HORARIO_ALMUERZO`… | Datos del local que se muestran en la app | Ver `application.properties` |

## Pruebas

```bash
./mvnw test
```

## Autor

**Zack Allcca Candia** · [zackallcca.dev](https://zackallcca.dev) · [LinkedIn](https://www.linkedin.com/in/zack-allcca-candia-6b0a88308) · [GitHub](https://github.com/allcacandia)
