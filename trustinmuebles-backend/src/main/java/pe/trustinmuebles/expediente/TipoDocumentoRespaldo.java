package pe.trustinmuebles.expediente;

/** v2.0 (tanda 4, RF48): tipo de un documento de respaldo del proyecto que sube el gestor. */
enum TipoDocumentoRespaldo {
    PARTIDA_REGISTRAL("Certificado literal de la partida registral"),
    HABILITACION_URBANA("Resolución de habilitación urbana"),
    OTRO("Otro documento de respaldo");

    private final String etiqueta;

    TipoDocumentoRespaldo(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    String etiqueta() {
        return etiqueta;
    }
}
