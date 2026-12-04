# Imprenta Ríos

Sistema web para administrar pedidos y apoyar la operación de una imprenta: clientes, diseños, calendario de producción, inventario, taller y mantenimiento.

## Tecnologías

- **Frontend:** React, TypeScript, Vite y Axios.
- **Backend:** Java 21, Spring Boot y Spring Security.
- **Base de datos:** MongoDB.
- **Autenticación:** JWT con permisos según el rol del empleado.

## Funcionalidades

- Gestión de pedidos y clientes, con seguimiento del estado de cada pedido.
- Registro de diseños con su archivo (PDF, JPG o CorelDRAW, hasta 200 MB) guardado en MongoDB con GridFS, versiones y descarga para el taller.
- Calendario de entregas con fechas límite, programación y reprogramación de entregas.
- Cronogramas de producción con responsable por etapa, mantenimientos asignados y validación de empalmes de horario.
- Revisión de existencias al capturar un pedido. Si no alcanza el material, el pedido queda "Pendiente de material" y se libera solo cuando entra el insumo.
- Consulta de asignaciones y reporte del avance de trabajos.
- Control de insumos, materiales y movimientos de inventario.
- Registro de maquinaria y mantenimiento.
- Acceso diferenciado para Dueño, Secretaría, Diseño y Manufactura.

## Estructura del repositorio

```text
.
├── imprenta-frontend/
│   └── src/
│       ├── components/   # Componentes reutilizables
│       ├── context/      # Estado de sesión
│       ├── hooks/        # Lógica reutilizable de las pantallas
│       ├── pages/        # Pantallas
│       ├── routes/       # Rutas de la aplicación
│       ├── services/     # Comunicación HTTP con el backend
│       ├── types/        # Tipos de datos de TypeScript
│       └── utils/        # Funciones auxiliares
└── imprenta-backend/
    └── src/main/java/.../
        ├── auth/         # JWT y seguridad
        ├── calendarizacion/
        ├── inventario/
        ├── mantenimiento/
        ├── pedidos/
        ├── usuarios/
        ├── config/
        └── exceptions/
```

En el backend, los **controladores** reciben solicitudes HTTP, los **servicios** aplican las reglas del negocio y los **repositorios** acceden a MongoDB. Los DTOs representan los datos que entran y salen de la API.

## Requisitos para desarrollo

- Java 21.
- Node.js y npm, compatibles con la versión de Vite del proyecto.
- MongoDB local o una instancia accesible mediante una URI.

## Configuración

Desde la raíz, crea el archivo de entorno del backend a partir del ejemplo:

```powershell
Copy-Item .env.example .env
```

Edita `.env` y configura, como mínimo, `APP_JWT_SECRET` con una clave aleatoria de al menos 32 caracteres. Para crear las cuentas iniciales, asigna contraseñas a `APP_ADMIN_PASSWORD` y, si se necesita, `APP_SECRETARIA_PASSWORD`. El backend no crea esas cuentas si las contraseñas están vacías.

Para el frontend, crea su archivo de entorno:

```powershell
Copy-Item .\imprenta-frontend\.env.example .\imprenta-frontend\.env.local
```

Los archivos `.env` contienen configuración local y no deben subirse al repositorio. Los archivos `.env.example` sirven como plantilla.

## Ejecutar en local

Inicia MongoDB primero. En una terminal, desde la raíz del repositorio, arranca el backend:

```powershell
.\imprenta-backend\mvnw.cmd -f .\imprenta-backend\pom.xml spring-boot:run
```

En otra terminal, instala dependencias y levanta el frontend:

```powershell
Set-Location .\imprenta-frontend
npm ci
npm run dev
```

Vite sirve el frontend y reenvía las solicitudes que empiezan por `/api` al backend en `http://localhost:8080`. La aplicación web queda disponible en la dirección local que indique Vite, normalmente `http://localhost:5173`.

## Comunicación entre frontend y backend

Las pantallas usan los servicios de `imprenta-frontend/src/services/` para llamar a la API REST. Axios, centralizado en `services/api.ts`, establece la URL base, adjunta el token JWT y maneja sesiones expiradas.

Por ejemplo, `GET /api/pedidos` consulta pedidos y `PATCH /api/pedidos/{id}/estado` cambia el estado de uno. El backend valida la solicitud, ejecuta la lógica de negocio, consulta o modifica MongoDB y devuelve una respuesta JSON.

El inicio de sesión usa `POST /api/empleados/login`. El frontend guarda el token recibido y lo envía en solicitudes posteriores como `Authorization: Bearer ...`.

Las rutas del frontend restringen las pantallas por rol para guiar la navegación. **La autorización de los datos también se valida en el backend** con Spring Security; ocultar o restringir una pantalla en el navegador no sustituye esa protección.

## Validaciones

Desde `imprenta-frontend/`:

```powershell
npm run build
npm run lint
```

Desde la raíz del repositorio:

```powershell
.\imprenta-backend\mvnw.cmd -f .\imprenta-backend\pom.xml test
```


## Equipo

Emiliano Márquez Esquer

José Adolfo Ortega Ruiz

María José Enriquez Lara

Chris Fitch Lopez

Dana Lucía Ríos Rendón 


## Materia

Proyecto Integrador
