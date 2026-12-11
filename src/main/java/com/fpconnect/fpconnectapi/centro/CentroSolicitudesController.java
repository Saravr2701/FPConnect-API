package com.fpconnect.fpconnectapi.centro;

import com.fpconnect.fpconnectapi.auth.AuthController;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/centros")
public class CentroSolicitudesController {
    private final JdbcTemplate jdbc;
    private final AuthController auth;
    public CentroSolicitudesController(
            JdbcTemplate jdbc,
            AuthController auth) {
        this.jdbc = jdbc;
        this.auth = auth;
    }
    @GetMapping("/{idCentro}/solicitudes")
    public ResponseEntity<?> obtenerSolicitudes(
            @PathVariable Long idCentro,
            @RequestHeader(
                    value = "Authorization",
                    required = false
            ) String autorizacion) {
        var usuario =auth.obtenerUsuarioAutenticado(autorizacion);
        if (usuario == null) {
            return ResponseEntity.status(401).body(
                    Map.of("mensaje", "Debes iniciar sesión")
            );
        }
        if (!"CENTRO_EDUCATIVO".equals(usuario.tipoCuenta())
                || !usuario.idUsuario().equals(idCentro)) {
            return ResponseEntity.status(403).body(
                    Map.of("mensaje", "No tienes permiso")
            );
        }
        List<Map<String, Object>> solicitudes =
                jdbc.queryForList("""
                    SELECT
                        s.id_solicitud AS "idSolicitud",
                        CONCAT_WS(' ', e.nombre,
                            e.apellido1, e.apellido2) AS alumno,
                        e.estudios::text AS estudios,
                        em.nombre AS empresa,
                        o.puesto,
                        o.descripcion,
                        s.estado_actual::text AS estado,
                        s.resultado::text AS resultado
                    FROM fpconnect.solicitud s
                    JOIN fpconnect.estudiante e
                        ON s.id_usuario_estudiante = e.id_usuario
                    JOIN fpconnect.oferta o
                        ON s.id_oferta = o.id_oferta
                    JOIN fpconnect.empresa em
                        ON o.id_usuario_empresa = em.id_usuario
                    WHERE e.id_usuario_centro = ?
                    ORDER BY s.fecha_solicitud DESC
                    """, idCentro);
        return ResponseEntity.ok(solicitudes);
    }
}