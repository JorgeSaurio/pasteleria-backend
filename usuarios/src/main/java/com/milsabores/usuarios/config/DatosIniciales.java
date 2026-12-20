package com.milsabores.usuarios.config;

import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.milsabores.usuarios.model.Rol;
import com.milsabores.usuarios.model.Usuario;
import com.milsabores.usuarios.repository.UsuarioRepository;

/**
 * Cuentas de prueba (una por rol, más una clienta de 50+ años para el RF-02) si la base está vacía.
 * Desactivado por defecto; se activa con usuarios.cargar-datos-iniciales=true SOLO en desarrollo/pruebas,
 * porque son credenciales de demostración con contraseñas conocidas.
 */
@Component
public class DatosIniciales implements CommandLineRunner {

    private final UsuarioRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final boolean activo;

    public DatosIniciales(UsuarioRepository repository, PasswordEncoder passwordEncoder,
            @Value("${usuarios.cargar-datos-iniciales:false}") boolean activo) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.activo = activo;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!activo || repository.count() > 0) return;

        crear("173743882", "Jorge", "Soto", "jorgesoto@gmail.com", "admin1", null, null,
                "Región Metropolitana", "Santiago", "Sin dirección", Rol.ADMINISTRADOR);
        crear("222222222", "Valentina", "Rojas", "vendedor@duoc.cl", "vende1", null, null,
                "Región Metropolitana", "Providencia", "Av. Providencia 1234", Rol.VENDEDOR);
        crear("111111111", "Pedro", "González", "cliente@gmail.com", "cliente1", null, "+56912345678",
                "Valparaíso", "Viña del Mar", "Calle Valparaíso 456", Rol.CLIENTE);
        crear("155555556", "Rosa", "Muñoz", "rosa@gmail.com", "rosa50", LocalDate.of(1968, 4, 12), null,
                "Región Metropolitana", "Ñuñoa", "Av. Irarrázaval 2020", Rol.CLIENTE);
    }

    private void crear(String run, String nombre, String apellidos, String email, String password,
            LocalDate fechaNacimiento, String telefono, String region, String comuna, String direccion, Rol rol) {
        Usuario u = new Usuario();
        u.setRun(run);
        u.setNombre(nombre);
        u.setApellidos(apellidos);
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode(password));
        u.setFechaNacimiento(fechaNacimiento);
        u.setTelefono(telefono);
        u.setRegion(region);
        u.setComuna(comuna);
        u.setDireccion(direccion);
        u.setRol(rol);
        repository.save(u);
    }
}
