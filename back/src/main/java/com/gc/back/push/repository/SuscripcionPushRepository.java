package com.gc.back.push.repository;

import com.gc.back.push.entity.SuscripcionPush;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface SuscripcionPushRepository extends JpaRepository<SuscripcionPush, Long> {

    Optional<SuscripcionPush> findByEndpoint(String endpoint);

    List<SuscripcionPush> findByUsuarioEmail(String email);

    boolean existsByEndpointAndUsuarioId(String endpoint, Long usuarioId);

    @Modifying
    @Transactional
    @Query("delete from SuscripcionPush s where s.endpoint = :endpoint and s.usuario.id = :usuarioId")
    int borrarDeUsuario(String endpoint, Long usuarioId);

    @Modifying
    @Transactional
    @Query("delete from SuscripcionPush s where s.endpoint = :endpoint")
    int borrarPorEndpoint(String endpoint);
}
