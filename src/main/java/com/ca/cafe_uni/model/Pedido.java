package com.ca.cafe_uni.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Pedido para recoger en el mostrador. Se paga al recoger.
 * El cliente no tiene cuenta: lo identifica un {@code token} aleatorio que se guarda en una cookie
 * de su navegador y que forma la URL de seguimiento.
 */
@Entity
@Table(name = "PEDIDO")
public class Pedido {

    public enum EstadoPedido {
        CONFIRMADO("Confirmado"),
        EN_PREPARACION("En preparación"),
        LISTO("Listo para recoger"),
        ENTREGADO("Entregado"),
        CANCELADO("Cancelado");

        private final String etiqueta;

        EstadoPedido(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        public String getEtiqueta() {
            return etiqueta;
        }

        public boolean isEnCurso() {
            return this == CONFIRMADO || this == EN_PREPARACION || this == LISTO;
        }

        /** Siguiente estado en el flujo normal, o null si ya terminó. */
        public EstadoPedido getSiguiente() {
            return switch (this) {
                case CONFIRMADO -> EN_PREPARACION;
                case EN_PREPARACION -> LISTO;
                case LISTO -> ENTREGADO;
                default -> null;
            };
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pedido")
    private Integer idPedido;

    /** Código corto para el mostrador, p. ej. "P-024". Se repite cada 1000 pedidos. */
    @Column(name = "codigo", length = 10)
    private String codigo;

    @Column(name = "token", nullable = false, unique = true, length = 36)
    private String token;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoPedido estado = EstadoPedido.CONFIRMADO;

    @Column(name = "total", nullable = false, precision = 10, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("idItem")
    private List<PedidoItem> items = new ArrayList<>();

    public void agregarItem(PedidoItem item) {
        item.setPedido(this);
        items.add(item);
    }

    /** "Latte de la casa y Croissant" / "A, B y C". */
    public String getResumen() {
        List<String> nombres = items.stream().map(PedidoItem::getNombre).distinct().toList();
        if (nombres.isEmpty()) return "";
        if (nombres.size() == 1) return nombres.get(0);
        return String.join(", ", nombres.subList(0, nombres.size() - 1)) + " y " + nombres.get(nombres.size() - 1);
    }

    /** Código con guion largo, como en el diseño: "P–024". */
    public String getCodigoVisible() {
        return codigo == null ? "" : codigo.replace('-', '–');
    }

    public Integer getIdPedido() {
        return idPedido;
    }

    public void setIdPedido(Integer idPedido) {
        this.idPedido = idPedido;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }

    public void setFechaCreacion(LocalDateTime fechaCreacion) {
        this.fechaCreacion = fechaCreacion;
    }

    public EstadoPedido getEstado() {
        return estado;
    }

    public void setEstado(EstadoPedido estado) {
        this.estado = estado;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public void setTotal(BigDecimal total) {
        this.total = total;
    }

    public List<PedidoItem> getItems() {
        return items;
    }

    public void setItems(List<PedidoItem> items) {
        this.items = items;
    }
}
