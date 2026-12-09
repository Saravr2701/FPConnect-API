package com.fpconnect.fpconnectapi.centro;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/centros")
public class CentroAlumnosController {
    private final JdbcTemplate jdbc;
    public CentroAlumnosController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/{idCentro}/alumnos")
    public ResponseEntity<List<Map<String, Object>>> obtenerAlumnos(
            @PathVariable Long idCentro) {
        List<Map<String, Object>> alumnos = jdbc.queryForList("""
            SELECT
                e.id_usuario AS "idUsuario",
                CONCAT_WS(' ', e.nombre, e.apellido1, e.apellido2) AS nombre,
                e.estudios::text AS estudios,
                COALESCE(e.descripcion, '') AS descripcion
            FROM fpconnect.estudiante e
            WHERE e.id_usuario_centro = ?
            ORDER BY e.nombre
            """, idCentro);
        return ResponseEntity.ok(alumnos);
    }
}
