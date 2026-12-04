package imprenta.sistema.imprentabackend.calendarizacion.controller;

import imprenta.sistema.imprentabackend.auth.UsuarioActual;
import imprenta.sistema.imprentabackend.calendarizacion.dtos.EntregaCalendarioDTO;
import imprenta.sistema.imprentabackend.calendarizacion.dtos.ReprogramarEntregaDTO;
import imprenta.sistema.imprentabackend.calendarizacion.service.ICalendarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Generar calendario (pantalla "Programar entregas"). Solo el dueño
@RestController
@RequestMapping("/api/calendario")
@RequiredArgsConstructor
public class CalendarioController {

    private final ICalendarioService calendarioService;

    @GetMapping("/entregas")
    public ResponseEntity<List<EntregaCalendarioDTO>> entregas() {
        return ResponseEntity.ok(calendarioService.listarEntregas());
    }

    @PostMapping("/entregas/programar")
    public ResponseEntity<List<EntregaCalendarioDTO>> programar() {
        return ResponseEntity.ok(calendarioService.programarEntregas(UsuarioActual.empleadoId()));
    }

    @PutMapping("/entregas/{pedidoId}")
    public ResponseEntity<List<EntregaCalendarioDTO>> reprogramar(@PathVariable String pedidoId,
                                                                  @Valid @RequestBody ReprogramarEntregaDTO dto) {
        return ResponseEntity.ok(calendarioService.reprogramarEntrega(
                pedidoId, dto.fechaEntrega(), UsuarioActual.empleadoId()));
    }
}
