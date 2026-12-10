package com.fpconnect.fpconnectapi.estudiante;

import com.fpconnect.fpconnectapi.auth.AuthController;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class EstudianteSolicitudController {

    private final JdbcTemplate jdbc;
    private final AuthController auth;

    public EstudianteSolicitudController(
            JdbcTemplate jdbc,
            AuthController auth) {
        this.jdbc = jdbc;
        this.auth = auth;
    }

    @GetMapping("/api/estudiantes/{idUsuario}/solicitudes")
    public List<Map<String, Object>> obtenerSolicitudes(
            @PathVariable Long idUsuario) {

        String sql = """
                SELECT e.nombre AS empresa,
                       o.puesto,
                       o.descripcion,
                       s.estado_actual::text AS estado,
                       s.resultado::text AS resultado
                FROM fpconnect.solicitud s
                JOIN fpconnect.oferta o
                    ON s.id_oferta = o.id_oferta
                JOIN fpconnect.empresa e
                    ON o.id_usuario_empresa = e.id_usuario
                JOIN fpconnect.usuario u
                    ON s.id_usuario_estudiante = u.id_usuario
                WHERE s.id_usuario_estudiante = ?
                ORDER BY s.id_solicitud DESC
                """;

        return jdbc.queryForList(sql, idUsuario);
    }

    public record DatosNuevaSolicitud(Long idOferta) {}

    @PostMapping("/api/estudiantes/{idUsuario}/solicitudes")
    public ResponseEntity<?> crearSolicitud(
            @PathVariable Long idUsuario,
            @RequestHeader(
                    value = "Authorization",
                    required = false
            ) String autorizacion,
            @RequestBody DatosNuevaSolicitud datos) {

        var usuario = auth.obtenerUsuarioAutenticado(
                autorizacion
        );

        if (usuario == null) {
            return ResponseEntity.status(401).body(
                    Map.of("mensaje", "Debes iniciar sesión")
            );
        }

        if (!"ESTUDIANTE".equals(usuario.tipoCuenta()) || !usuario.idUsuario().equals(idUsuario)) {

            return ResponseEntity.status(403).body(
                    Map.of("mensaje", "No tienes permiso")
            );
        }

        if (datos == null
                || datos.idOferta() == null
                || datos.idOferta() <= 0) {

            return ResponseEntity.badRequest().body(
                    Map.of("mensaje", "Oferta no válida")
            );
        }

        List<Map<String, Object>> ofertas =
                jdbc.queryForList("""
                    SELECT estado::text AS estado
                    FROM fpconnect.oferta
                    WHERE id_oferta = ?
                    """, datos.idOferta());

        if (ofertas.isEmpty()) {
            return ResponseEntity.status(404).body(
                    Map.of("mensaje", "La oferta no existe")
            );
        }

        if (!"ACTIVA".equals(ofertas.get(0).get("estado"))) {

            return ResponseEntity.status(409).body(
                    Map.of("mensaje", "La oferta está cerrada")
            );
        }

        List<Long> nuevasSolicitudes =
                jdbc.queryForList("""
                    INSERT INTO fpconnect.solicitud
                        (id_usuario_estudiante,
                         id_oferta,
                         estado_actual,
                         resultado)
                    VALUES (?, ?, 'ENVIADA', 'PENDIENTE')
                    ON CONFLICT
                        (id_usuario_estudiante, id_oferta)
                    DO NOTHING
                    RETURNING id_solicitud
                    """,
                        Long.class,
                        idUsuario,
                        datos.idOferta()
                );

        if (nuevasSolicitudes.isEmpty()) {
            return ResponseEntity.status(409).body(
                    Map.of(
                            "mensaje",
                            "Ya estás inscrito en esta oferta"
                    )
            );
        }

        return ResponseEntity.status(201).body(
                Map.of(
                        "mensaje", "Inscripción realizada correctamente",
                        "idSolicitud", nuevasSolicitudes.get(0),
                        "estado", "ENVIADA",
                        "resultado", "PENDIENTE"
                )
        );
    }
}
