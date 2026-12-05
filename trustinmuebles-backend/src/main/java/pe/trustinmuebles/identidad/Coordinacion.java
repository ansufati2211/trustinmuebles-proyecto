package pe.trustinmuebles.identidad;

import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * v2.0 (tanda 4): quién es cuenta de coordinación. No hay un rol COORDINADOR: coordina el rol GESTOR y las cuentas de
 * asesor listadas en {@code app.asesores.coordinadores} (por omisión asesor-01), como en RN28 (tanda 2).
 */
@Component
public class Coordinacion {
    private final Set<String> coordinadores;

    Coordinacion(@Value("${app.asesores.coordinadores:asesor-01}") String coordinadores) {
        this.coordinadores = Set.copyOf(CuentasAsesores.de(coordinadores));
    }

    /** El rol GESTOR, o un ASESOR cuya cuenta está en app.asesores.coordinadores. */
    public boolean esCoordinador(UsuarioActual u) {
        return u != null && (u.rol() == Rol.GESTOR
                || (u.rol() == Rol.ASESOR && coordinadores.contains(u.codigoCuenta())));
    }
}
