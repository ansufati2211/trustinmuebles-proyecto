package pe.trustinmuebles.expediente;

/**
 * v2.0 (tanda 4, RF48): estado legal del proyecto según sus documentos de respaldo. Es información de confianza que
 * registra el gestor; no interviene en el motor de reglas ni en el indicador A.
 */
enum EstadoLegal {
    RUSTICO("Predio rústico (sin habilitación urbana)"),
    HABILITACION_APROBADA("Habilitación urbana aprobada"),
    INSCRITO("Habilitación urbana inscrita en el Registro de Predios");

    private final String etiqueta;

    EstadoLegal(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    String etiqueta() {
        return etiqueta;
    }
}
