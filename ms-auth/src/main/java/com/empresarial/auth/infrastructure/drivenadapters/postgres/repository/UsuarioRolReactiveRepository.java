package com.empresarial.auth.infrastructure.drivenadapters.postgres.repository;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.empresarial.auth.infrastructure.drivenadapters.postgres.entity.UsuarioRolEntity;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
@Repository
public interface UsuarioRolReactiveRepository extends ReactiveCrudRepository<UsuarioRolEntity, Long> {
	@org.springframework.data.r2dbc.repository.Query("SELECT EXISTS(SELECT 1 FROM usuario_rol WHERE usuario_id=:userId AND rol_id=:roleId)")
	Mono<Boolean> existsLink(@Param("userId") Long userId, @Param("roleId") Long roleId);
	@Modifying @Query("INSERT INTO usuario_rol (usuario_id, rol_id) VALUES (:userId, :roleId)")
	Mono<Integer> insertLink(@Param("userId") Long userId, @Param("roleId") Long roleId);
	@Modifying @Query("DELETE FROM usuario_rol WHERE usuario_id=:userId AND rol_id=:roleId")
	Mono<Integer> deleteLink(@Param("userId") Long userId, @Param("roleId") Long roleId);
	
	Mono<UsuarioRolEntity>findByUsuarioIdAndRolId(Long idUsuario,Long idRol);
	
	Flux<UsuarioRolEntity> findByUsuarioId(Long usuarioId);

}
