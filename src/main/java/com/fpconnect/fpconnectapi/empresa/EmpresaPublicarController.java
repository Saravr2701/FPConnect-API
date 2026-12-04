package com.fpconnect.fpconnectapi.empresa;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/empresas")
public class EmpresaPublicarController {

    private final JdbcTemplate jdbc;

    public EmpresaPublicarController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record DatosOferta(
            String titulo,
            String ciclo,
            String ubicacion,
            Integer plazas,
            String descripcion,
            String requisitos
    ) {}

    private boolean datosValidos(DatosOferta datos) {
        return datos != null
                && datos.titulo() != null && !datos.titulo().isBlank()
                && datos.ciclo() != null
                && Set.of("DAM", "DAW", "ASIR", "SMR", "ADE", "TCAE")
                .contains(datos.ciclo())
                && datos.ubicacion() != null && !datos.ubicacion().isBlank()
                && datos.plazas() != null && datos.plazas() > 0
                && datos.descripcion() != null && !datos.descripcion().isBlank()
                && datos.requisitos() != null && !datos.requisitos().isBlank();
    }

    @PostMapping("/{idEmpresa}/ofertas")
    public ResponseEntity<?> publicarOferta(
            @PathVariable Long idEmpresa,
            @RequestBody DatosOferta datos) {

        if (!datosValidos(datos)) {
            return ResponseEntity.badRequest()
                    .body("Datos de la oferta no válidos");
        }

        Boolean existeEmpresa = jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM fpconnect.empresa WHERE id_usuario = ?)",
                Boolean.class,
                idEmpresa
        );

        if (!Boolean.TRUE.equals(existeEmpresa)) {
            return ResponseEntity.notFound().build();
        }

        Long idOferta = jdbc.queryForObject("""
                INSERT INTO fpconnect.oferta
                    (id_usuario_empresa, puesto, area, descripcion,
                     numero_plazas, requisitos, ubicacion, estudios)
                VALUES (?, ?, 'Formación práctica', ?, ?, ?, ?,
                        CAST(? AS fpconnect.estudios_enum))
                RETURNING id_oferta
                """,
                Long.class,
                idEmpresa,
                datos.titulo(),
                datos.descripcion(),
                datos.plazas(),
                datos.requisitos(),
                datos.ubicacion(),
                datos.ciclo()
        );

        return ResponseEntity.status(201).body(
                Map.of(
                        "id", idOferta,
                        "mensaje", "Oferta publicada correctamente"
                )
        );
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
                    estudios = CAST(? AS fpconnect.estudios_enum),
                    ubicacion = ?,
                    numero_plazas = ?,
                    descripcion = ?,
                    requisitos = ?
                WHERE id_oferta = ?
                  AND id_usuario_empresa = ?
                """,
                datos.titulo(),
                datos.ciclo(),
                datos.ubicacion(),
                datos.plazas(),
                datos.descripcion(),
                datos.requisitos(),
                idOferta,
                idEmpresa
        );

        if (modificadas == 0) {
            return ResponseEntity.status(404)
                    .body("Oferta no encontrada");
        }

        return ResponseEntity.ok("Oferta modificada correctamente");
    }
}
