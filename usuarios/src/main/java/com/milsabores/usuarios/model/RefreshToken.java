package com.milsabores.usuarios.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Token de renovación. Solo se guarda su hash SHA-256: si alguien lee la base de datos,
 * no obtiene tokens utilizables. Cada uso lo revoca y emite uno nuevo (rotación).
 */
@Entity
@Table(name = "Refresh_Token")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_run", nullable = false)
    private Usuario usuario;

    @Column(nullable = false)
    private Instant expiraEn;

    @Column(nullable = false)
    private boolean revocado;

    public RefreshToken() {}

    public RefreshToken(String tokenHash, Usuario usuario, Instant expiraEn) {
        this.tokenHash = tokenHash;
        this.usuario = usuario;
        this.expiraEn = expiraEn;
    }

    public boolean estaVigente(Instant ahora) {
        return !revocado && expiraEn.isAfter(ahora);
    }

    public Long getId() { return id; }

    public String getTokenHash() { return tokenHash; }

    public Usuario getUsuario() { return usuario; }

    public Instant getExpiraEn() { return expiraEn; }

    public boolean isRevocado() { return revocado; }
    public void setRevocado(boolean revocado) { this.revocado = revocado; }
}
