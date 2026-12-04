package imprenta.sistema.imprentabackend.calendarizacion.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Etapas de producción de un pedido, calculadas hacia atrás desde la fecha de entrega.
 * Diseño 2 días, Impresión 3 días, Acabado 2 días y Entrega el día acordado.
 * Cada día es de 8:00 a 17:00.
 */
public final class PlanEtapas {

    public static final String DISENO = "Diseño";
    public static final String IMPRESION = "Impresión";
    public static final String ACABADO = "Acabado";
    public static final String ENTREGA = "Entrega";

    public record Etapa(String nombre, LocalDateTime inicio, LocalDateTime fin) {}

    private PlanEtapas() {}

    public static List<Etapa> calcular(LocalDateTime entrega) {
        LocalDate fechaFin = entrega.toLocalDate();
        Etapa entregaEtapa = crear(ENTREGA, fechaFin, 1);
        Etapa acabado = crear(ACABADO, fechaFin.minusDays(1), 2);
        Etapa impresion = crear(IMPRESION, acabado.inicio().toLocalDate().minusDays(1), 3);
        Etapa diseno = crear(DISENO, impresion.inicio().toLocalDate().minusDays(1), 2);
        return List.of(diseno, impresion, acabado, entregaEtapa);
    }

    // Último momento para terminar la producción y llegar a tiempo a la entrega (fin del acabado)
    public static LocalDateTime fechaLimiteProduccion(LocalDateTime entrega) {
        return etapa(entrega, ACABADO).fin();
    }

    // Cuándo tendría que empezar el diseño para cumplir la entrega
    public static LocalDateTime inicioNecesario(LocalDateTime entrega) {
        return calcular(entrega).get(0).inicio();
    }

    public static Etapa etapa(LocalDateTime entrega, String nombre) {
        return calcular(entrega).stream()
                .filter(e -> e.nombre().equals(nombre))
                .findFirst()
                .orElseThrow();
    }

    public static boolean esEntrega(String nombreActividad) {
        return nombreActividad != null && nombreActividad.toLowerCase().contains("entrega");
    }

    private static Etapa crear(String nombre, LocalDate fechaFin, int dias) {
        LocalDate inicio = fechaFin.minusDays(dias - 1L);
        return new Etapa(nombre, inicio.atTime(8, 0), fechaFin.atTime(17, 0));
    }
}
