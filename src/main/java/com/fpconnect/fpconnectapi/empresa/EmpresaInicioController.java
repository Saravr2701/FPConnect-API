package com.fpconnect.fpconnectapi.empresa;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/empresas")
public class EmpresaInicioController {

    private final JdbcTemplate jdbc;

    public EmpresaInicioController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record DatosOferta(
            String titulo,
            String ciclo,
            String ubicacion,
            Integer plazas,
            String descripcion,
            String requisitos,
            String area
    ) {}

    private boolean existeEmpresa(Long idEmpresa) {
        Boolean existe = jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM fpconnect.empresa WHERE id_usuario = ?)",
                Boolean.class,
                idEmpresa
        );
        return Boolean.TRUE.equals(existe);
    }

    private boolean datosValidos(DatosOferta d) {
        return d != null
                && d.titulo() != null && !d.titulo().isBlank()
                && d.ubicacion() != null && !d.ubicacion().isBlank()
                && d.descripcion() != null && !d.descripcion().isBlank()
                && d.area() != null && !d.area().isBlank()
                && d.plazas() != null && d.plazas() > 0
                && Set.of("DAM", "DAW", "ASIR", "SMR", "ADE", "TCAE")
                .contains(d.ciclo());
    }

    @GetMapping("/{idEmpresa}/ofertas")
    public List<Map<String, Object>> obtenerOfertas(
            @PathVariable Long idEmpresa) {

        return jdbc.queryForList("""
                SELECT id_oferta AS id,
                       puesto AS titulo,
                       estudios::text AS ciclo,
                       ubicacion,
                       numero_plazas AS plazas,
                       descripcion,
                       COALESCE(requisitos, '') AS requisitos,
                       area,
                       CASE
                           WHEN estado = 'ACTIVA' THEN 'Activa'
                           ELSE 'Finalizada'
                       END AS estado
                FROM fpconnect.oferta
                WHERE id_usuario_empresa = ?
                ORDER BY fecha_publicacion DESC, id_oferta DESC
                """, idEmpresa);
    }

    @GetMapping("/{idEmpresa}/ofertas/{idOferta}/candidaturas")
    public List<Map<String, Object>> obtenerCandidaturas(
            @PathVariable Long idEmpresa,
            @PathVariable Long idOferta) {

        return jdbc.queryForList("""
                SELECT s.id_solicitud AS "idSolicitud",
                       s.id_oferta AS "idOferta",
                       CONCAT_WS(' ', e.nombre, e.apellido1, e.apellido2) AS alumno,
                       e.estudios::text AS ciclo,
                       CASE
                           WHEN s.resultado = 'ACEPTADA' THEN 'Aceptada'
                           WHEN s.resultado = 'RECHAZADA' THEN 'Rechazada'
                           ELSE 'Pendiente'
                       END AS estado
                FROM fpconnect.solicitud s
                JOIN fpconnect.estudiante e
                    ON s.id_usuario_estudiante = e.id_usuario
                JOIN fpconnect.oferta o
                    ON s.id_oferta = o.id_oferta
                WHERE o.id_usuario_empresa = ?
                  AND o.id_oferta = ?
                ORDER BY s.fecha_solicitud DESC
                """, idEmpresa, idOferta);
    }

    @PostMapping("/{idEmpresa}/ofertas")
    public ResponseEntity<?> publicarOferta(
            @PathVariable Long idEmpresa,
            @RequestBody DatosOferta datos) {

        if (!existeEmpresa(idEmpresa)) {
            return ResponseEntity.notFound().build();
        }

        if (!datosValidos(datos)) {
            return ResponseEntity.badRequest()
                    .body("Datos de la oferta no válidos");
        }

        Long idOferta = jdbc.queryForObject("""
                INSERT INTO fpconnect.oferta
                    (id_usuario_empresa, puesto, area, descripcion,
                     numero_plazas, requisitos, ubicacion, estudios)
                VALUES (?, ?, ?, ?, ?, ?, ?,
                        CAST(? AS fpconnect.estudios_enum))
                RETURNING id_oferta
                """,
                Long.class,
                idEmpresa,
                datos.titulo(),
                datos.area(),
                datos.descripcion(),
                datos.plazas(),
                datos.requisitos(),
                datos.ubicacion(),
                datos.ciclo()
        );

        return ResponseEntity.status(201)
                .body(Map.of(
                        "id", idOferta,
                        "mensaje", "Oferta publicada correctamente"
                ));
    }

    @PutMapping("/{idEmpresa}/ofertas/{idOferta}")
    public ResponseEntity<String> modificarOferta(
            @PathVariable Long idEmpresa,
            @PathVariable Long idOferta,
            @RequestBody DatosOferta datos) {

        if (!datosValidos(datos)) {
            return ResponseEntity.badRequest()
                    .body("Datos de la oferta no válidos");
        }

        int modificadas = jdbc.update("""
                UPDATE fpconnect.oferta
                SET puesto = ?,
                    area = ?,
                    descripcion = ?,
                    numero_plazas = ?,
                    requisitos = ?,
                    ubicacion = ?,
                    estudios = CAST(? AS fpconnect.estudios_enum)
                WHERE id_oferta = ?
                  AND id_usuario_empresa = ?
                """,
                datos.titulo(),
                datos.area(),
                datos.descripcion(),
                datos.plazas(),
                datos.requisitos(),
                datos.ubicacion(),
                datos.ciclo(),
                idOferta,
                idEmpresa
        );

        if (modificadas == 0) {
            return ResponseEntity.status(404).body("Oferta no encontrada");
        }

        return ResponseEntity.ok("Oferta modificada correctamente");
    }

    @PatchMapping("/{idEmpresa}/ofertas/{idOferta}/estado")
    public ResponseEntity<String> cambiarEstado(
            @PathVariable Long idEmpresa,
            @PathVariable Long idOferta,
            @RequestBody Map<String, String> datos) {

        String estado = datos.get("estado");

        if (!"ACTIVA".equals(estado) && !"CERRADA".equals(estado)) {
            return ResponseEntity.badRequest()
                    .body("El estado debe ser ACTIVA o CERRADA");
        }

        int modificadas = jdbc.update("""
                UPDATE fpconnect.oferta
                SET estado = CAST(? AS fpconnect.estado_oferta_enum)
                WHERE id_oferta = ?
                  AND id_usuario_empresa = ?
                """, estado, idOferta, idEmpresa);

        if (modificadas == 0) {
            return ResponseEntity.status(404).body("Oferta no encontrada");
        }

        return ResponseEntity.ok("Estado actualizado correctamente");
    }

    @DeleteMapping("/{idEmpresa}/ofertas/{idOferta}")
    public ResponseEntity<String> eliminarOferta(
            @PathVariable Long idEmpresa,
            @PathVariable Long idOferta) {

        Boolean existe = jdbc.queryForObject("""
                SELECT EXISTS(
                    SELECT 1 FROM fpconnect.oferta
                    WHERE id_oferta = ?
                      AND id_usuario_empresa = ?
                )
                """, Boolean.class, idOferta, idEmpresa);

        if (!Boolean.TRUE.equals(existe)) {
            return ResponseEntity.status(404).body("Oferta no encontrada");
        }

        Boolean tieneSolicitudes = jdbc.queryForObject("""
                SELECT EXISTS(
                    SELECT 1 FROM fpconnect.solicitud
                    WHERE id_oferta = ?
                )
                """, Boolean.class, idOferta);

        if (Boolean.TRUE.equals(tieneSolicitudes)) {
            return ResponseEntity.status(409)
                    .body("No se puede eliminar una oferta con candidaturas");
        }

        try {
            int eliminadas = jdbc.update("""
                    DELETE FROM fpconnect.oferta
                    WHERE id_oferta = ?
                      AND id_usuario_empresa = ?
                    """, idOferta, idEmpresa);

            if (eliminadas == 0) {
                return ResponseEntity.status(404)
                        .body("Oferta no encontrada");
            }

            return ResponseEntity.ok("Oferta eliminada correctamente");

        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(409)
                    .body("No se puede eliminar: existen datos relacionados");
        }
    }
}
