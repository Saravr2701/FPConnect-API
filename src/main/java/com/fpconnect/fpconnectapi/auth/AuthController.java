package com.fpconnect.fpconnectapi.auth;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.ConcurrentHashMap;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final JdbcTemplate jdbc;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final Map<String, Sesion> sesiones = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private static final Pattern EMAIL =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    public AuthController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }
    public record DatosRegistroCentro(
            String nombre,
            String codigo,
            String ciudad,
            String direccion,
            List<String> ciclos,
            String email,
            String contrasena,
            Boolean aceptaTerminos
    ) {}
    public record DatosRegistroEmpresa(
            String nombre,
            String cif,
            String ciudad,
            String direccion,
            String sector,
            String email,
            String contrasena,
            Boolean aceptaTerminos
    ) {}
    public record DatosRegistroEstudiante(
            String nombre,
            String apellidos,
            String centro,
            String ciclo,
            String email,
            String contrasena,
            Boolean aceptaTerminos,
            String descripcion,
            List<Long> habilidades
    ) {}
    public record DatosLogin(
            String email,
            String contrasena,
            String tipoCuenta
    ) {}
    private record Sesion(
            Long idUsuario,
            String tipoCuenta,
            Instant caducidad
    ) {}
    public record UsuarioAutenticado(
            Long idUsuario,
            String tipoCuenta
    ) {}
    @PostMapping("/registro/centro")
    @Transactional
    public ResponseEntity<?> registrarCentro(@RequestBody DatosRegistroCentro datos) {
        if (datos == null
                || datos.nombre() == null || datos.nombre().isBlank()
                || datos.ciudad() == null || datos.ciudad().isBlank()
                || datos.direccion() == null || datos.direccion().isBlank()
                || datos.ciclos() == null || datos.ciclos().isEmpty()) {
            return error(HttpStatus.BAD_REQUEST,
                    "Completa todos los campos obligatorios");
        }
        String error = validarCuenta(
                datos.email(), datos.contrasena(),
                datos.aceptaTerminos()
        );
        if (error != null) {
            return error(HttpStatus.BAD_REQUEST, error);
        }
        Set<String> ciclos = new LinkedHashSet<>();
        try {
            for (String ciclo : datos.ciclos()) {
                ciclos.add(convertirCiclo(ciclo));
            }
        } catch (IllegalArgumentException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        Long idUsuario = jdbc.queryForObject("""
                INSERT INTO fpconnect.usuario
                    (email, contrasena_hash, tipo_cuenta,
                     acepta_terminos, fecha_aceptacion_terminos)
                VALUES (?, ?, 'CENTRO_EDUCATIVO', TRUE, CURRENT_TIMESTAMP)
                RETURNING id_usuario
                """,
                Long.class, datos.email().trim(),
                encoder.encode(datos.contrasena())
        );
        jdbc.update("""
                INSERT INTO fpconnect.centro_educativo
                    (id_usuario, nombre, ciudad, pais, codigo, direccion)
                VALUES (?, ?, ?, 'España', ?, ?)
                """,
                idUsuario,
                datos.nombre().trim(),
                datos.ciudad().trim(),
                opcional(datos.codigo()),
                datos.direccion().trim()
        );
        for (String ciclo : ciclos) {
            jdbc.update("""
                    INSERT INTO fpconnect.centro_estudio
                        (id_usuario_centro, estudio)
                    VALUES (?, CAST(? AS fpconnect.estudios_enum))
                    ON CONFLICT DO NOTHING
                    """,
                    idUsuario, ciclo
            );
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(respuesta(idUsuario, "CENTRO_EDUCATIVO",
                        "Centro educativo registrado correctamente"));
    }
    @PostMapping("/registro/empresa")
    @Transactional
    public ResponseEntity<?> registrarEmpresa(
            @RequestBody DatosRegistroEmpresa datos) {
        if (datos == null
                || datos.nombre() == null || datos.nombre().isBlank()
                || datos.cif() == null || datos.cif().isBlank()
                || datos.ciudad() == null || datos.ciudad().isBlank()
                || datos.direccion() == null || datos.direccion().isBlank()
                || datos.sector() == null || datos.sector().isBlank()) {
            return error(HttpStatus.BAD_REQUEST,
                    "Completa todos los campos obligatorios");
        }
        String error = validarCuenta(
                datos.email(), datos.contrasena(),
                datos.aceptaTerminos()
        );
        if (error != null) {
            return error(HttpStatus.BAD_REQUEST, error);
        }
        Long idUsuario = jdbc.queryForObject("""
                INSERT INTO fpconnect.usuario
                    (email, contrasena_hash, tipo_cuenta,
                     acepta_terminos, fecha_aceptacion_terminos)
                VALUES (?, ?, 'EMPRESA', TRUE, CURRENT_TIMESTAMP)
                RETURNING id_usuario
                """,
                Long.class,
                datos.email().trim(),
                encoder.encode(datos.contrasena())
        );
        jdbc.update("""
                INSERT INTO fpconnect.empresa
                    (id_usuario, nombre, calle, numero_calle,
                     ciudad, pais, cif, direccion, sector)
                VALUES (?, ?, NULL, NULL, ?, 'España', ?, ?, ?)
                """,
                idUsuario,
                datos.nombre().trim(),
                datos.ciudad().trim(),
                datos.cif().trim(),
                datos.direccion().trim(),
                datos.sector().trim()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(respuesta(idUsuario, "EMPRESA",
                        "Empresa registrada correctamente"));
    }
    @PostMapping("/registro/estudiante")
    @Transactional
    public ResponseEntity<?> registrarEstudiante(@RequestBody DatosRegistroEstudiante datos) {
        if (datos == null
                || datos.nombre() == null || datos.nombre().isBlank()
                || datos.apellidos() == null || datos.apellidos().isBlank()
                || datos.centro() == null || datos.centro().isBlank()
                || datos.ciclo() == null || datos.ciclo().isBlank()) {
            return error(HttpStatus.BAD_REQUEST,
                    "Completa todos los campos obligatorios");
        }
        String error = validarCuenta(
                datos.email(), datos.contrasena(),
                datos.aceptaTerminos()
        );
        if (error != null) {
            return error(HttpStatus.BAD_REQUEST, error);
        }
        String ciclo;
        try {
            ciclo = convertirCiclo(datos.ciclo());
        } catch (IllegalArgumentException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        List<Map<String, Object>> centros = jdbc.queryForList("""
                SELECT id_usuario, ciudad, pais
                FROM fpconnect.centro_educativo
                WHERE LOWER(BTRIM(nombre)) = LOWER(BTRIM(?))
                """,
                datos.centro().trim()
        );
        if (centros.isEmpty()) {
            return error(HttpStatus.NOT_FOUND,
                    "No existe ese centro educativo. Comprueba su nombre.");
        }
        if (centros.size() > 1) {
            return error(HttpStatus.CONFLICT,
                    "Hay varios centros con ese nombre.");
        }
        Map<String, Object> centro = centros.get(0);
        Long idCentro = ((Number) centro.get("id_usuario")).longValue();
        String ciudad = (String) centro.get("ciudad");
        String pais = (String) centro.get("pais");
        String[] apellidos = datos.apellidos().trim().split("\\s+", 2);
        String apellido1 = apellidos[0];
        String apellido2 = apellidos.length > 1 ? apellidos[1] : "";
        // test exits habilidades
        if (datos.habilidades() != null) {
            for (Long idHabilidad : datos.habilidades()) {
                if (idHabilidad == null || idHabilidad <= 0) {
                    return error(HttpStatus.BAD_REQUEST, "Habilidad no válida");
                }
                Boolean existe = jdbc.queryForObject("""
                        SELECT EXISTS (
                            SELECT 1
                            FROM fpconnect.habilidad
                            WHERE id_habilidad = ?
                        )
                        """, Boolean.class, idHabilidad);
                if (!Boolean.TRUE.equals(existe)) {
                    return error(HttpStatus.BAD_REQUEST, "Habilidad no válida");
                }
            }
        }
        Long idUsuario = jdbc.queryForObject("""
                INSERT INTO fpconnect.usuario
                    (email, contrasena_hash, tipo_cuenta,
                     acepta_terminos, fecha_aceptacion_terminos)
                VALUES (?, ?, 'ESTUDIANTE', TRUE, CURRENT_TIMESTAMP)
                RETURNING id_usuario
                """,
                Long.class,
                datos.email().trim(),
                encoder.encode(datos.contrasena())
        );
        jdbc.update("""
                INSERT INTO fpconnect.estudiante
                    (id_usuario, nombre, apellido1, apellido2,
                     ciudad, pais, id_usuario_centro, estudios, descripcion)
                VALUES (?, ?, ?, ?, ?, ?, ?,
                        CAST(? AS fpconnect.estudios_enum), ?)
                """,
                idUsuario,
                datos.nombre().trim(),
                apellido1,
                apellido2,
                ciudad,
                pais,
                idCentro,
                ciclo,
                opcional(datos.descripcion())
        );
        if (datos.habilidades() != null) {
            for (Long idHabilidad : datos.habilidades()) {
                jdbc.update("""
                        INSERT INTO fpconnect.estudiante_habilidad
                            (id_usuario_estudiante, id_habilidad)
                        VALUES (?, ?)
                        ON CONFLICT DO NOTHING
                        """, idUsuario, idHabilidad);
            }
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(respuesta(idUsuario, "ESTUDIANTE",
                        "Estudiante registrado correctamente"));
    }
    @PostMapping("/login")
    public ResponseEntity<?> iniciarSesion(@RequestBody DatosLogin datos) {
        if (datos == null
                || datos.email() == null || datos.email().isBlank()
                || datos.contrasena() == null || datos.contrasena().isBlank()
                || datos.tipoCuenta() == null || datos.tipoCuenta().isBlank()) {
            return error(HttpStatus.BAD_REQUEST,
                    "Introduce correo, contraseña y tipo de cuenta");
        }
        String tipo = datos.tipoCuenta().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ESTUDIANTE", "EMPRESA", "CENTRO_EDUCATIVO").contains(tipo)) {
            return error(HttpStatus.BAD_REQUEST, "Tipo de cuenta no válido");
        }
        List<Map<String, Object>> usuarios = jdbc.queryForList("""
                SELECT id_usuario AS "idUsuario",
                       contrasena_hash AS "contrasenaHash",
                       tipo_cuenta::text AS "tipoCuenta"
                FROM fpconnect.usuario
                WHERE LOWER(email) = LOWER(?)
                """, datos.email().trim());
        if (usuarios.isEmpty()) {
            return error(HttpStatus.UNAUTHORIZED,
                    "Correo o contraseña incorrectos");
        }
        Map<String, Object> usuario = usuarios.get(0);
        String tipoGuardado = (String) usuario.get("tipoCuenta");
        String hash = (String) usuario.get("contrasenaHash");
        if (!tipo.equals(tipoGuardado) || hash == null) {
            return error(HttpStatus.UNAUTHORIZED,
                    "Correo o contraseña incorrectos");
        }
        boolean coincide;
        try {
            coincide = encoder.matches(datos.contrasena(), hash);
        } catch (IllegalArgumentException ex) {
            coincide = false;
        }
        if (!coincide) {
            return error(HttpStatus.UNAUTHORIZED,
                    "Correo o contraseña incorrectos");
        }
        Long idUsuario = ((Number) usuario.get("idUsuario")).longValue();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
        sesiones.put(token, new Sesion(
                idUsuario,
                tipoGuardado,
                Instant.now().plus(1, ChronoUnit.HOURS)
        ));
        Map<String, Object> respuesta =
                respuesta(idUsuario, tipoGuardado, "Inicio de sesión correcto");
        respuesta.put("token", token);
        return ResponseEntity.ok(respuesta);
    }
    public UsuarioAutenticado obtenerUsuarioAutenticado(String autorizacion) {
        if (autorizacion == null || !autorizacion.startsWith("Bearer ")) {
            return null;
        }
        String token = autorizacion.substring(7);
        Sesion sesion = sesiones.get(token);
        if (sesion == null) {
            return null;
        }
        if (!Instant.now().isBefore(sesion.caducidad())) {
            sesiones.remove(token);
            return null;
        }
        return new UsuarioAutenticado(
                sesion.idUsuario(),
                sesion.tipoCuenta()
        );
    }
    private String validarCuenta(
            String email,
            String contrasena,
            Boolean aceptaTerminos) {
        if (email == null || !EMAIL.matcher(email.trim()).matches()) {
            return "Correo electrónico no válido";
        }
        if (contrasena == null || contrasena.isBlank()) {
            return "La contraseña es obligatoria";
        }
        if (contrasena.getBytes(StandardCharsets.UTF_8).length > 72) {
            return "La contraseña es demasiado larga";
        }
        if (!Boolean.TRUE.equals(aceptaTerminos)) {
            return "Debes aceptar los términos y condiciones";
        }
        return null;
    }
    private String convertirCiclo(String ciclo) {
        if (ciclo == null || ciclo.isBlank()) {
            throw new IllegalArgumentException("Hay un ciclo formativo no válido");
        }
        String valor = Normalizer.normalize(
                ciclo.trim(), Normalizer.Form.NFD
        );
        valor = valor.replaceAll("\\p{M}", "")
                .replaceAll("\\s+", " ")
                .toUpperCase(Locale.ROOT);
        if (valor.startsWith("DAM")) return "DAM";
        if (valor.startsWith("DAW")) return "DAW";
        if (valor.startsWith("SMR")) return "SMR";
        if (valor.startsWith("ASIR")) return "ASIR";
        if (valor.equals("ADE")
                || valor.equals("ADMINISTRACION Y FINANZAS")) {
            return "ADE";
        }
        if (valor.equals("TCAE")) return "TCAE";
        if (valor.startsWith("EDUCACION INFANTIL")) {
            return "EDUCACION_INFANTIL";
        }
        if (valor.startsWith("INTEGRACION SOCIAL")) {
            return "INTEGRACION_SOCIAL";
        }
        if (valor.startsWith("MEDIACION COMUNICATIVA")) {
            return "MEDIACION_COMUNICATIVA";
        }
        if (valor.startsWith("PROYECTOS DE EDIFICACION")) {return "PROYECTOS_EDIFICACION";
        }
        if (valor.equals("OTRO")
                || valor.equals("OTROS")) {return "OTRO";
        }
        throw new IllegalArgumentException(
                "Ciclo formativo no reconocido: " + ciclo);
    }
    private String opcional(String valor) {
        return valor == null || valor.isBlank()
                ? null : valor.trim();
    }
    private Map<String, Object> respuesta(
            Long idUsuario,
            String tipoCuenta,
            String mensaje) {
        Map<String, Object> resultado = new LinkedHashMap<>();
        resultado.put("idUsuario", idUsuario);
        resultado.put("tipoCuenta", tipoCuenta);
        resultado.put("mensaje", mensaje);
        return resultado;
    }
    private ResponseEntity<Map<String, String>> error(
            HttpStatus estado,
            String mensaje) {
        return ResponseEntity.status(estado)
                .body(Map.of("mensaje", mensaje));
    }
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<Map<String, String>> duplicado(
            DuplicateKeyException ex) {
        return error(HttpStatus.CONFLICT,
                "El correo, código o CIF ya está registrado.");
    }
}
