package com.fpconnect.fpconnectapi.estudiante;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
import java.util.Map;

@RestController
public class EstudianteSolicitudController {

    private final JdbcTemplate jdbc;

    public EstudianteSolicitudController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/solicitudes")
    public List<Map<String, Object>> obtenerSolicitudes() {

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
                WHERE u.email = 'estudiante.demo@fpconnect.test'
                ORDER BY s.id_solicitud DESC
                """;

        return jdbc.queryForList(sql);
    }
}
