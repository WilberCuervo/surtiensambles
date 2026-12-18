package com.empresarial.auth.infrastructure.drivenadapters.postgres.repository;

import java.time.Instant;

import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;

import com.empresarial.auth.infrastructure.drivenadapters.postgres.entity.UsuarioEntity;

import reactor.core.publisher.Mono;

@Repository
public interface UsuarioReactiveRepository extends ReactiveCrudRepository<UsuarioEntity, Long> {
    @Query("SELECT * FROM usuario WHERE lower(btrim(username)) = :username")
    Mono<UsuarioEntity> findByUsername(@Param("username") String username);

    @Query("SELECT * FROM usuario WHERE lower(btrim(email)) = :email")
    Mono<UsuarioEntity> findByEmail(@Param("email") String email);

    @Query("SELECT EXISTS (SELECT 1 FROM usuario WHERE lower(btrim(username)) = :username)")
    Mono<Boolean> existsByUsername(@Param("username") String username);

    @Query("SELECT EXISTS (SELECT 1 FROM usuario WHERE lower(btrim(email)) = :email)")
    Mono<Boolean> existsByEmail(@Param("email") String email);

    @Query("SELECT EXISTS (SELECT 1 FROM usuario WHERE lower(btrim(username)) = :username AND id <> :id)")
    Mono<Boolean> existsByUsernameAndIdNot(@Param("username") String username, @Param("id") Long id);

    @Query("SELECT EXISTS (SELECT 1 FROM usuario WHERE lower(btrim(email)) = :email AND id <> :id)")
    Mono<Boolean> existsByEmailAndIdNot(@Param("email") String email, @Param("id") Long id);

    @Modifying
    @Query("""
            UPDATE usuario
            SET username = :username,
                email = :email,
                status = :status,
                email_verified_at = :emailVerifiedAt,
                updated_at = :updatedAt
            WHERE id = :id
            """)
    Mono<Integer> updateIdentity(@Param("id") Long id, @Param("username") String username,
            @Param("email") String email, @Param("status") String status,
            @Param("emailVerifiedAt") Instant emailVerifiedAt, @Param("updatedAt") Instant updatedAt);
}
