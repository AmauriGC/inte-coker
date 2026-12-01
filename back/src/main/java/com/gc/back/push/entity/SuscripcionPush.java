package com.gc.back.push.entity;

import com.gc.back.common.entity.EntidadBase;
import com.gc.back.usuario.entity.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;

/**
 * Un navegador (teléfono o computadora) que aceptó recibir avisos push de una cuenta.
 * El endpoint es la dirección del servicio push del navegador; p256dh y auth cifran el mensaje.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "suscripciones_push")
public class SuscripcionPush extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Usuario usuario;

    @Column(nullable = false, unique = true, length = 500)
    private String endpoint;

    @Column(nullable = false, length = 100)
    private String p256dh;

    @Column(nullable = false, length = 40)
    private String auth;

    /** Navegador, para reconocerla (por ejemplo "Chrome en Android"). */
    @Column(length = 150)
    private String agente;

    /** Último aviso que se le mandó. */
    @Column(name = "usada_en")
    private Instant usadaEn;
}
