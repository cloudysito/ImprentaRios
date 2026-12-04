package imprenta.sistema.imprentabackend.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> {})
                .sessionManagement(s ->
                        s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((request, response, ex) -> {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.setContentType("application/problem+json");
                            response.setCharacterEncoding("UTF-8");
                            response.getWriter().write(
                                    "{\"title\":\"No autenticado\",\"status\":401,"
                                            + "\"detail\":\"Tu sesión expiró. Inicia sesión de nuevo.\"}");
                        })
                )
                .authorizeHttpRequests(auth -> auth

                        // Rutas públicas
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/empleados/login", "/error").permitAll()

                        // Empleados: sólo el dueño
                        .requestMatchers("/api/empleados/**")
                        .hasRole("DUENO")

                        // Cambiar estado: dueño y manufactura
                        .requestMatchers(HttpMethod.PATCH, "/api/pedidos/*/estado")
                        .hasAnyRole("DUENO", "MANUFACTURA")

                        // Pedidos: consultar
                        .requestMatchers(HttpMethod.GET, "/api/pedidos/**")
                        .hasAnyRole("DUENO", "SECRETARIA", "DISENADOR", "MANUFACTURA")

                        // Pedidos: crear y editar
                        .requestMatchers(HttpMethod.POST, "/api/pedidos")
                        .hasAnyRole("DUENO", "SECRETARIA")

                        .requestMatchers(HttpMethod.PUT, "/api/pedidos/*")
                        .hasAnyRole("DUENO", "SECRETARIA")

                        // Pedidos: eliminar
                        .requestMatchers(HttpMethod.DELETE, "/api/pedidos/*")
                        .hasRole("DUENO")

                        // Clientes
                        .requestMatchers(HttpMethod.GET, "/api/cliente", "/api/cliente/*")
                        .hasAnyRole("DUENO", "SECRETARIA")

                        .requestMatchers(HttpMethod.POST, "/api/cliente")
                        .hasAnyRole("DUENO", "SECRETARIA")

                        .requestMatchers(HttpMethod.PUT, "/api/cliente/*")
                        .hasAnyRole("DUENO", "SECRETARIA")

                        .requestMatchers(HttpMethod.DELETE, "/api/cliente/*")
                        .hasRole("DUENO")

                        // Archivos de diseño
                        .requestMatchers(HttpMethod.GET, "/api/archivo_disenio", "/api/archivo_disenio/*")
                        .hasAnyRole("DUENO", "SECRETARIA", "DISENADOR", "MANUFACTURA")

                        .requestMatchers(HttpMethod.POST, "/api/archivo_disenio")
                        .hasAnyRole("DUENO", "DISENADOR")

                        .requestMatchers(HttpMethod.PUT, "/api/archivo_disenio/*")
                        .hasAnyRole("DUENO", "DISENADOR")

                        .requestMatchers(HttpMethod.DELETE, "/api/archivo_disenio/*")
                        .hasAnyRole("DUENO", "DISENADOR")

                        // Inventario
                        .requestMatchers(HttpMethod.GET, "/api/insumo", "/api/insumo/*")
                        .hasAnyRole("DUENO", "SECRETARIA", "MANUFACTURA")

                        .requestMatchers(HttpMethod.POST, "/api/insumo")
                        .hasAnyRole("DUENO", "MANUFACTURA")

                        .requestMatchers(HttpMethod.PUT, "/api/insumo/*")
                        .hasAnyRole("DUENO", "MANUFACTURA")

                        .requestMatchers(HttpMethod.DELETE, "/api/insumo/*")
                        .hasRole("DUENO")

                        .requestMatchers(HttpMethod.GET, "/api/material", "/api/material/*")
                        .hasAnyRole("DUENO", "SECRETARIA", "DISENADOR", "MANUFACTURA")

                        .requestMatchers(HttpMethod.POST, "/api/material")
                        .hasAnyRole("DUENO", "MANUFACTURA")

                        .requestMatchers(HttpMethod.PUT, "/api/material/*")
                        .hasAnyRole("DUENO", "MANUFACTURA")

                        .requestMatchers(HttpMethod.DELETE, "/api/material/*")
                        .hasRole("DUENO")

                        // Calendarización: consultar (calendario y cronograma son de solo lectura para todos)
                        .requestMatchers(HttpMethod.GET, "/api/actividad", "/api/actividad/*")
                        .hasAnyRole("DUENO", "SECRETARIA", "DISENADOR", "MANUFACTURA")

                        .requestMatchers(HttpMethod.POST, "/api/actividad")
                        .hasRole("DUENO")

                        .requestMatchers(HttpMethod.PUT, "/api/actividad/*")
                        .hasRole("DUENO")

                        .requestMatchers(HttpMethod.DELETE, "/api/actividad/*")
                        .hasRole("DUENO")

                        .requestMatchers(HttpMethod.POST, "/api/actividad/cronograma/*")
                        .hasRole("DUENO")

                        .requestMatchers(HttpMethod.DELETE, "/api/actividad/cronograma/*")
                        .hasRole("DUENO")

                        .requestMatchers(HttpMethod.DELETE, "/api/tipo-producto/*")
                        .hasRole("DUENO")

                        .requestMatchers(HttpMethod.GET, "/api/tipo-producto")
                        .hasAnyRole("DUENO", "SECRETARIA", "DISENADOR", "MANUFACTURA")

                        // Inventario: entradas y salidas de stock
                        .requestMatchers(HttpMethod.POST, "/api/insumo/*/movimientos")
                        .hasAnyRole("DUENO", "MANUFACTURA")
                        // Taller: reportar avance y terminar trabajos
                        .requestMatchers(HttpMethod.POST, "/api/actividad/*/avance", "/api/actividad/*/terminar")
                        .hasAnyRole("DUENO", "MANUFACTURA")
                        // Mantenimiento: el listado (nombre y próximo servicio) lo ve todo el personal
                        // para mostrar los paros en calendario y cronograma
                        .requestMatchers(HttpMethod.GET, "/api/maquinas")
                        .hasAnyRole("DUENO", "SECRETARIA", "DISENADOR", "MANUFACTURA")
                        // Mantenimiento de maquinaria: detalle e historial
                        .requestMatchers(HttpMethod.GET, "/api/maquinas", "/api/maquinas/**")
                        .hasAnyRole("DUENO", "MANUFACTURA")
                        .requestMatchers("/api/maquinas", "/api/maquinas/**")
                        .hasRole("DUENO")
                        // Archivos de diseño: el archivo real lo sube diseño y lo descarga quien lo necesite
                        .requestMatchers(HttpMethod.POST, "/api/archivo_disenio/*/contenido")
                        .hasAnyRole("DUENO", "DISENADOR")
                        .requestMatchers(HttpMethod.GET, "/api/archivo_disenio/*/contenido")
                        .hasAnyRole("DUENO", "SECRETARIA", "DISENADOR", "MANUFACTURA")
                        // Generar cronograma: asignar mantenimientos
                        .requestMatchers(HttpMethod.POST, "/api/actividad/mantenimiento")
                        .hasRole("DUENO")
                        // Generar calendario (programar entregas)
                        .requestMatchers("/api/calendario", "/api/calendario/**")
                        .hasRole("DUENO")
                        // Cualquier otra ruta requiere login
                        .anyRequest().authenticated()
                )
                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }
}