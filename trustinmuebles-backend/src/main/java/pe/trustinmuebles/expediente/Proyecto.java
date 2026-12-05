package pe.trustinmuebles.expediente;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * v1.0 (etapa 3a): proyecto de urbanización de la inmobiliaria. Agrupa los lotes de su plano y, opcionalmente, apunta al
 * caso de su partida matriz, cuyo indicador A se muestra en los lotes que todavía no tienen caso propio.
 */
@Entity
@Table(name = "proyecto")
@Getter
@Setter
class Proyecto {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Nombre en minúsculas, sin tildes y con guiones (CodigoProyecto). Es el que va en la URL. */
    @Column(nullable = false, unique = true, length = 80)
    private String codigo;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(length = 80)
    private String distrito;

    @Column(length = 1500)
    private String descripcion;

    /** Recorrido o video publicado por la inmobiliaria. Solo se muestra si hay enlace. */
    @Column(name = "recorrido_url", length = 300)
    private String recorridoUrl;

    /** Código del caso de la partida matriz; null si el proyecto no la tiene registrada. */
    @Column(name = "caso_matriz_codigo", length = 40)
    private String casoMatrizCodigo;

    /** v1.0 (etapa 9): dirección del proyecto; opcional. */
    @Column(length = 200)
    private String direccion;

    /** v1.0 (etapa 9): enlace de mapa (https) que abre «Cómo llegar» en otra pestaña; opcional. */
    @Column(name = "mapa_url", length = 500)
    private String mapaUrl;

    /** v1.0 (etapa 9): condiciones de pago en texto libre, hasta 500 caracteres; opcional. Sin cálculos. */
    @Column(name = "condiciones_pago", length = 500)
    private String condicionesPago;

    // ------------------------------------------------ v2.0 (tanda 4, RF48): respaldo registral y legal (V28)
    // Solo metadatos no personales: nunca nombres, DNI ni teléfonos de titulares o representantes.

    /** Partida registral de la habilitación: 8 dígitos. */
    @Column(name = "partida_registral", length = 8)
    private String partidaRegistral;

    /** Zona u oficina registral («XI – Ica»). */
    @Column(name = "zona_registral", length = 80)
    private String zonaRegistral;

    @Column(name = "habilitacion_denominacion", length = 150)
    private String habilitacionDenominacion;

    /** Entidad que aprobó la habilitación urbana («Municipalidad Provincial de Ica»). */
    @Column(name = "habilitacion_entidad", length = 150)
    private String habilitacionEntidad;

    /** Número de la resolución de habilitación urbana. */
    @Column(name = "habilitacion_resolucion", length = 120)
    private String habilitacionResolucion;

    @Column(name = "habilitacion_fecha")
    private java.time.LocalDate habilitacionFecha;

    @Column(name = "uso_aprobado", length = 120)
    private String usoAprobado;

    @Column(name = "area_total_ha", precision = 12, scale = 4)
    private java.math.BigDecimal areaTotalHa;

    @Column(name = "area_total_m2", precision = 14, scale = 2)
    private java.math.BigDecimal areaTotalM2;

    @Column(name = "numero_manzanas")
    private Integer numeroManzanas;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_legal", length = 30)
    private EstadoLegal estadoLegal;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    @OneToMany(mappedBy = "proyecto", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden asc")
    private List<HitoProyecto> hitos = new ArrayList<>();

    @PrePersist
    void alCrear() {
        if (creadoEn == null) creadoEn = Instant.now();
    }
}
