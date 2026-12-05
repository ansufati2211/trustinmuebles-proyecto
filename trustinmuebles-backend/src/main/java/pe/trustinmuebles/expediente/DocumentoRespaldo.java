package pe.trustinmuebles.expediente;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/**
 * v2.0 (tanda 4, RF48): documento de respaldo legal del proyecto (certificado literal, resolución de habilitación urbana).
 * El sistema no genera estos documentos: solo guarda, cifrado en el módulo de almacenamiento, el PDF que sube el gestor.
 */
@Entity
@Table(name = "documento_respaldo_proyecto")
@Getter
@Setter
class DocumentoRespaldo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "proyecto_id")
    private Proyecto proyecto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoDocumentoRespaldo tipo;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(name = "archivo_id", nullable = false, length = 36)
    private String archivoId;

    /** Cuenta que lo subió (código de cuenta, no un dato personal). */
    @Column(name = "subido_por", length = 40)
    private String subidoPor;

    @Column(name = "cargado_en", nullable = false, updatable = false)
    private Instant cargadoEn;

    @PrePersist
    void alCrear() {
        if (cargadoEn == null) cargadoEn = Instant.now();
    }
}
