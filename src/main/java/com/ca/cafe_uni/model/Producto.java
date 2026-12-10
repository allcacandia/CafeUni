package com.ca.cafe_uni.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Set;

@Entity
@Table(name = "PRODUCTO")
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_producto")
    private Integer idProducto;

    @Column(name = "nombre", nullable = false, length = 50)
    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 50, message = "El nombre admite hasta 50 caracteres")
    private String nombre;

    @Enumerated(EnumType.STRING)
    @NotNull(message = "La categoria es obligatoria")
    @Column(name = "categoria", nullable = false, length = 20)
    private CategoriaProducto categoria;

    @Column(name = "imagen")
    private String imagen;

    /** Descripción corta que se muestra en la carta, el detalle y el menú del día. */
    @Column(name = "descripcion", length = 200)
    @Size(max = 200, message = "La descripción admite hasta 200 caracteres")
    private String descripcion;

    /** Precio de venta. Obligatorio para los productos de la carta; el menú del día usa el precio de su tipo. */
    @Column(name = "precio", precision = 10, scale = 2)
    @DecimalMin(value = "0.00", message = "El precio no puede ser negativo")
    private BigDecimal precio;

    /** Recargo por el tamaño grande (16 oz). Si es nulo, el producto no ofrece elegir tamaño. */
    @Column(name = "recargo_grande", precision = 10, scale = 2)
    @DecimalMin(value = "0.00", message = "El recargo no puede ser negativo")
    private BigDecimal recargoGrande;

    /** Si el cliente puede elegir el tipo de leche. */
    @Column(name = "con_leche")
    private Boolean conLeche = false;

    /** Producto destacado como "Combo del día" en la portada. */
    @Column(name = "destacado")
    private Boolean destacado = false;

    public enum CategoriaProducto {
        cafe("Café"),
        panaderia("Panadería"),
        comida("Comida"),
        plato("Plato de fondo (menú del día)"),
        entrada("Entrada (menú del día)"),
        postre("Postre (menú del día)");

        /** Categorías que se venden sueltas en la carta. */
        public static final Set<CategoriaProducto> CARTA = EnumSet.of(cafe, panaderia, comida);

        private final String etiqueta;

        CategoriaProducto(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        public String getEtiqueta() {
            return etiqueta;
        }

        public boolean isCarta() {
            return CARTA.contains(this);
        }
    }

    /** Tipos de leche que se ofrecen en los productos con leche. */
    public static final java.util.List<String> TIPOS_LECHE =
            java.util.List.of("Entera", "Descremada", "Deslactosada", "Avena");

    public Integer getIdProducto() {
        return idProducto;
    }

    public void setIdProducto(Integer idProducto) {
        this.idProducto = idProducto;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getImagen() {
        return imagen;
    }

    public void setImagen(String imagen) {
        this.imagen = imagen;
    }

    /**
     * URL para mostrar la imagen en las plantillas. {@code imagen} puede ser una URL completa
     * (imagen subida a Supabase Storage) o un nombre de archivo (imágenes incluidas en el repo,
     * servidas desde {@code /images}). No es una columna: JPA usa acceso por campo.
     */
    public String getImagenUrl() {
        if (imagen == null || imagen.isBlank()) return "";
        if (imagen.startsWith("https://") || imagen.startsWith("http://")) return imagen;
        return "/images/" + imagen;
    }

    public CategoriaProducto getCategoria() {
        return categoria;
    }

    public void setCategoria(CategoriaProducto categoria) {
        this.categoria = categoria;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public void setPrecio(BigDecimal precio) {
        this.precio = precio;
    }

    public BigDecimal getRecargoGrande() {
        return recargoGrande;
    }

    public void setRecargoGrande(BigDecimal recargoGrande) {
        this.recargoGrande = recargoGrande;
    }

    public boolean isConLeche() {
        return Boolean.TRUE.equals(conLeche);
    }

    public void setConLeche(boolean conLeche) {
        this.conLeche = conLeche;
    }

    public boolean isDestacado() {
        return Boolean.TRUE.equals(destacado);
    }

    public void setDestacado(boolean destacado) {
        this.destacado = destacado;
    }

    /** Se puede pedir suelto: es de la carta y tiene precio. */
    public boolean isVendible() {
        return categoria != null && categoria.isCarta() && precio != null;
    }

    /** Ofrece elegir entre 12 oz y 16 oz. */
    public boolean isConTamanos() {
        return recargoGrande != null;
    }
}
