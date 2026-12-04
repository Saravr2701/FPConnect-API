package com.fpconnect.fpconnectapi.estudiante;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
import java.util.Map;

@RestController
public class EstudianteOfertaController {

    private final JdbcTemplate jdbc;

    public EstudianteOfertaController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/ofertas")
    public List<Map<String, Object>> obtenerOfertas() {

        String sql = """
                SELECT o.id_oferta AS "idOferta",
                       e.nombre AS empresa,
                       o.puesto,
                       o.descripcion
                FROM fpconnect.oferta o
                JOIN fpconnect.empresa e
                    ON o.id_usuario_empresa = e.id_usuario
                WHERE o.estado = 'ACTIVA'
                ORDER BY o.fecha_publicacion DESC
                """;

        return jdbc.queryForList(sql);
    }
}
