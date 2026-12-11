package com.fpconnect.fpconnectapi.estudiante;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/habilidades")
public class HabilidadesController {

    private final JdbcTemplate jdbc;

    public HabilidadesController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    public List<Map<String, Object>> obtenerHabilidades() {
        return jdbc.queryForList("""
            SELECT id_habilidad AS "idHabilidad", nombre
            FROM fpconnect.habilidad
            ORDER BY nombre
        """);
    }
}
