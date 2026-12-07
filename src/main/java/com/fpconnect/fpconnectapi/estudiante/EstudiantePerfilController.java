package com.fpconnect.fpconnectapi.estudiante;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/estudiantes")
public class EstudiantePerfilController {

    private final JdbcTemplate jdbc;

    public EstudiantePerfilController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/{idUsuario}/perfil")
    public ResponseEntity<Map<String, Object>> obtenerPerfil(
            @PathVariable Long idUsuario) {

        List<Map<String, Object>> estudiantes = jdbc.queryForList("""
                SELECT e.id_usuario AS "idUsuario",
                       CONCAT_WS(' ', e.nombre, e.apellido1, e.apellido2) AS nombre,
                       e.estudios::text AS estudios,
                       COALESCE(e.descripcion, '') AS descripcion
                FROM fpconnect.estudiante e
                WHERE e.id_usuario = ?
                """, idUsuario);

        if (estudiantes.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Map<String, Object> perfil = new LinkedHashMap<>(estudiantes.get(0));

        List<String> habilidades = jdbc.queryForList("""
                SELECT h.nombre
                FROM fpconnect.estudiante_habilidad eh
                JOIN fpconnect.habilidad h
                    ON eh.id_habilidad = h.id_habilidad
                WHERE eh.id_usuario_estudiante = ?
                ORDER BY h.nombre
                """, String.class, idUsuario);

        perfil.put("habilidades", habilidades);

        return ResponseEntity.ok(perfil);
    }
}
