package com.milsabores.usuarios.service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.milsabores.usuarios.dto.request.UsuarioRequestDTO;
import com.milsabores.usuarios.dto.response.PaginaResponseDTO;
import com.milsabores.usuarios.dto.response.UsuarioResponseDTO;
import com.milsabores.usuarios.exception.ConflictException;
import com.milsabores.usuarios.exception.ResourceNotFoundException;
import com.milsabores.usuarios.exception.SolicitudInvalidaException;
import com.milsabores.usuarios.model.Rol;
import com.milsabores.usuarios.model.Usuario;
import com.milsabores.usuarios.repository.RefreshTokenRepository;
import com.milsabores.usuarios.repository.UsuarioRepository;

@Service
public class UsuarioService {

    private static final Logger log = LoggerFactory.getLogger(UsuarioService.class);
    private static final String MENSAJE_REVISAR = "Revisa los campos marcados.";

    private final UsuarioRepository usuarioRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;

    public UsuarioService(UsuarioRepository usuarioRepository, RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder, AuthService authService) {
        this.usuarioRepository = usuarioRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public PaginaResponseDTO<UsuarioResponseDTO> listar(String busqueda, Integer pagina, Integer tamanoPagina) {
        String termino = normalizar(busqueda);
        List<Usuario> filtrados = usuarioRepository.findAll(Sort.by("nombre", "apellidos")).stream()
                .filter(u -> termino.isEmpty() || normalizar(String.join(" ", u.getNombre(), u.getApellidos(),
                        u.getEmail(), u.getRun())).contains(termino))
                .toList();

        int total = filtrados.size();
        int tamano = (tamanoPagina != null && tamanoPagina > 0) ? tamanoPagina : Math.max(total, 1);
        int totalPaginas = Math.max(1, (int) Math.ceil((double) total / tamano));
        int actual = Math.min(Math.max(1, pagina == null ? 1 : pagina), totalPaginas);
        int desde = Math.min((actual - 1) * tamano, total);
        int hasta = Math.min(desde + tamano, total);

        List<UsuarioResponseDTO> items = filtrados.subList(desde, hasta).stream().map(UsuarioResponseDTO::desde).toList();
        return new PaginaResponseDTO<>(items, total, actual, tamano);
    }

    @Transactional(readOnly = true)
    public UsuarioResponseDTO obtener(String run) {
        return UsuarioResponseDTO.desde(buscar(run));
    }

    /** RF-01: el registro público siempre crea un Cliente, aunque el cuerpo traiga otro rol. */
    @Transactional
    public UsuarioResponseDTO registrar(UsuarioRequestDTO dto) {
        return crearInterno(dto, Rol.CLIENTE);
    }

    /** RF-22: el administrador elige el rol. */
    @Transactional
    public UsuarioResponseDTO crear(UsuarioRequestDTO dto) {
        Rol rol = Rol.desde(dto.rol()).orElseThrow(() -> new SolicitudInvalidaException(MENSAJE_REVISAR,
                Map.of("rol", "Selecciona un tipo de usuario.")));
        return crearInterno(dto, rol);
    }

    @Transactional
    public UsuarioResponseDTO actualizar(String run, UsuarioRequestDTO dto) {
        Usuario usuario = buscar(run);
        if (dto.rol() != null && !dto.rol().isBlank()) {
            Rol nuevoRol = Rol.desde(dto.rol()).orElseThrow(() -> new SolicitudInvalidaException(MENSAJE_REVISAR,
                    Map.of("rol", "Tipo de usuario inválido.")));
            if (usuario.getRol() == Rol.ADMINISTRADOR && nuevoRol != Rol.ADMINISTRADOR && esUltimoAdmin()) {
                throw new ConflictException("No se puede quitar el rol al último administrador.");
            }
            usuario.setRol(nuevoRol);
        }
        aplicarDatos(usuario, dto);
        return UsuarioResponseDTO.desde(usuario);
    }

    /** RF-06: el usuario edita sus datos, pero nunca su rol ni su RUN. */
    @Transactional
    public UsuarioResponseDTO actualizarPerfil(String runActual, UsuarioRequestDTO dto) {
        Usuario usuario = buscar(runActual);
        aplicarDatos(usuario, dto);
        return UsuarioResponseDTO.desde(usuario);
    }

    @Transactional
    public void eliminar(String run, String runActual) {
        Usuario usuario = buscar(run);
        if (usuario.getRun().equals(ValidadorRun.limpiar(runActual))) {
            throw new ConflictException("No puedes eliminar tu propia cuenta.");
        }
        if (usuario.getRol() == Rol.ADMINISTRADOR && esUltimoAdmin()) {
            throw new ConflictException("No se puede eliminar al último administrador.");
        }
        refreshTokenRepository.eliminarDeUsuario(usuario.getRun());
        usuarioRepository.delete(usuario);
        log.info("[UsuarioService] Usuario eliminado run={}", usuario.getRun());
    }

    private UsuarioResponseDTO crearInterno(UsuarioRequestDTO dto, Rol rol) {
        String run = ValidadorRun.limpiar(dto.run());
        ValidadorRun.validar(run).ifPresent(error -> {
            throw new SolicitudInvalidaException(MENSAJE_REVISAR, Map.of("run", error));
        });
        if (dto.password() == null || dto.password().isBlank()) {
            throw new SolicitudInvalidaException(MENSAJE_REVISAR, Map.of("password", "Ingresa una contraseña."));
        }
        if (usuarioRepository.existsById(run)) {
            throw new ConflictException("RUN ya registrado.", Map.of("run", "RUN ya registrado."));
        }

        Usuario usuario = new Usuario();
        usuario.setRun(run);
        usuario.setRol(rol);
        aplicarDatos(usuario, dto);
        Usuario guardado = usuarioRepository.save(usuario);
        log.info("[UsuarioService] Usuario creado run={} rol={}", guardado.getRun(), guardado.getRol());
        return UsuarioResponseDTO.desde(guardado);
    }

    private void aplicarDatos(Usuario usuario, UsuarioRequestDTO dto) {
        String email = dto.email().trim().toLowerCase(Locale.ROOT);
        if (usuarioRepository.existsByEmailIgnoreCaseAndRunNot(email, usuario.getRun())) {
            throw new ConflictException("Ya existe un usuario con ese correo.",
                    Map.of("email", "Ya existe un usuario con ese correo."));
        }

        usuario.setNombre(dto.nombre().trim());
        usuario.setApellidos(dto.apellidos().trim());
        usuario.setEmail(email);
        usuario.setFechaNacimiento(dto.fechaNacimiento());
        usuario.setTelefono(textoOnull(dto.telefono()));
        usuario.setRegion(dto.region().trim());
        usuario.setComuna(dto.comuna().trim());
        usuario.setDireccion(dto.direccion().trim());

        if (dto.password() != null && !dto.password().isBlank()) {
            boolean esCambio = usuario.getPasswordHash() != null;
            usuario.setPasswordHash(passwordEncoder.encode(dto.password()));
            if (esCambio) authService.revocarSesiones(usuario.getRun());
        }
    }

    private Usuario buscar(String run) {
        return usuarioRepository.findById(ValidadorRun.limpiar(run))
                .orElseThrow(() -> new ResourceNotFoundException("El usuario no existe."));
    }

    private boolean esUltimoAdmin() {
        return usuarioRepository.countByRol(Rol.ADMINISTRADOR) <= 1;
    }

    private static String normalizar(String texto) {
        if (texto == null) return "";
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).trim();
    }

    private static String textoOnull(String texto) {
        return (texto == null || texto.isBlank()) ? null : texto.trim();
    }
}
