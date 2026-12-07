package com.fpconnect.fpconnectapi.empresa;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/empresas")
public class EmpresaCandidaturasController {

    private final JdbcTemplate jdbc;

    public EmpresaCandidaturasController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // MOSTRAR TODAS LAS CANDIDATURAS O LAS DE UNA OFERTA
    @GetMapping("/{idEmpresa}/candidaturas")
    public List<Map<String, Object>> obtenerCandidaturas(
            @PathVariable Long idEmpresa,
            @RequestParam(required = false) Long idOferta) {

        String sql = """
                SELECT s.id_solicitud AS "idSolicitud",
                       s.id_oferta AS "idOferta",
                       CONCAT_WS(' ', e.nombre, e.apellido1, e.apellido2) AS alumno,
                       e.estudios::text AS ciclo,
                       o.puesto AS titulo,
                       CASE
                           WHEN s.resultado = 'ACEPTADA' THEN 'Aceptada'
                           WHEN s.resultado = 'RECHAZADA' THEN 'Rechazada'
                           WHEN o.estado = 'CERRADA' THEN 'Finalizada'
                           ELSE 'Pendiente'
                       END AS estado
                FROM fpconnect.solicitud s
                JOIN fpconnect.estudiante e
                    ON s.id_usuario_estudiante = e.id_usuario
                JOIN fpconnect.oferta o
                    ON s.id_oferta = o.id_oferta
                WHERE o.id_usuario_empresa = ?
                """;

        if (idOferta != null) {
            sql += " AND o.id_oferta = ?";
            sql += " ORDER BY s.fecha_solicitud DESC";

            return jdbc.queryForList(sql, idEmpresa, idOferta);
        }

        sql += " ORDER BY s.fecha_solicitud DESC";

        return jdbc.queryForList(sql, idEmpresa);
    }

    // ACEPTAR O RECHAZAR UNA CANDIDATURA
    @Transactional
    @PatchMapping("/{idEmpresa}/candidaturas/{idSolicitud}/resultado")
    public ResponseEntity<String> resolverCandidatura(
            @PathVariable Long idEmpresa,
            @PathVariable Long idSolicitud,
            @RequestBody Map<String, String> datos) {

        String resultado = datos.get("resultado");

        if (!"ACEPTADA".equals(resultado)
                && !"RECHAZADA".equals(resultado)) {
            return ResponseEntity.badRequest()
                    .body("Resultado no válido");
        }

        // Buscar la solicitud y bloquear su oferta durante la operación
        List<Map<String, Object>> filas = jdbc.queryForList("""
                SELECT o.id_oferta AS "idOferta",
                       o.estado::text AS "estadoOferta",
                       o.numero_plazas AS plazas,
                       s.resultado::text AS "resultadoActual"
                FROM fpconnect.solicitud s
                JOIN fpconnect.oferta o
                    ON s.id_oferta = o.id_oferta
                WHERE s.id_solicitud = ?
                  AND o.id_usuario_empresa = ?
                FOR UPDATE OF o
                """, idSolicitud, idEmpresa);

        if (filas.isEmpty()) {
            return ResponseEntity.status(404)
                    .body("Candidatura no encontrada");
        }

        Map<String, Object> candidatura = filas.get(0);

        if (!"ACTIVA".equals(candidatura.get("estadoOferta"))) {
            return ResponseEntity.status(409)
                    .body("La oferta está cerrada");
        }

        if (!"PENDIENTE".equals(candidatura.get("resultadoActual"))) {
            return ResponseEntity.status(409)
                    .body("Esta candidatura ya está resuelta");
        }

        // Comprobar plazas antes de aceptar
        if ("ACEPTADA".equals(resultado)) {

            Long idOferta = ((Number) candidatura.get("idOferta")).longValue();
            int plazas = ((Number) candidatura.get("plazas")).intValue();

            Long aceptadas = jdbc.queryForObject("""
                    SELECT COUNT(*)
                    FROM fpconnect.solicitud
                    WHERE id_oferta = ?
                      AND resultado = 'ACEPTADA'
                    """, Long.class, idOferta);

            if (aceptadas != null && aceptadas >= plazas) {
                return ResponseEntity.status(409)
                        .body("No quedan plazas disponibles");
            }
        }

        // Guardar el resultado en PostgreSQL
        int actualizadas = jdbc.update("""
                UPDATE fpconnect.solicitud
                SET estado_actual = 'RESUELTA',
                    resultado = CAST(? AS fpconnect.resultado_solicitud_enum)
                WHERE id_solicitud = ?
                  AND resultado = 'PENDIENTE'
                """, resultado, idSolicitud);

        if (actualizadas == 0) {
            return ResponseEntity.status(409)
                    .body("La candidatura ya no está pendiente");
        }

        return ResponseEntity.ok(
                "Candidatura " + resultado.toLowerCase() + " correctamente"
        );
    }
}
