package com.ca.cafe_uni.repository;

import com.ca.cafe_uni.model.Pedido;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Integer> {

    @EntityGraph(attributePaths = "items")
    Optional<Pedido> findByToken(String token);

    @EntityGraph(attributePaths = "items")
    List<Pedido> findByTokenInOrderByFechaCreacionDesc(Collection<String> tokens);

    @EntityGraph(attributePaths = "items")
    List<Pedido> findByEstadoInOrderByFechaCreacionAsc(Collection<Pedido.EstadoPedido> estados);

    @EntityGraph(attributePaths = "items")
    List<Pedido> findByEstadoInAndFechaCreacionAfterOrderByFechaCreacionDesc(
            Collection<Pedido.EstadoPedido> estados, LocalDateTime desde);

    long countByFechaCreacionBetweenAndEstadoNot(LocalDateTime inicio, LocalDateTime fin, Pedido.EstadoPedido estado);
}
