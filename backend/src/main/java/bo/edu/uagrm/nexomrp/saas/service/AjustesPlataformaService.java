package bo.edu.uagrm.nexomrp.saas.service;

import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.AjustesPlataforma;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.AjustesResponse;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.PlataformaPublica;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.ServicioPlataforma;
import bo.edu.uagrm.nexomrp.saas.model.AjustePlataforma;
import bo.edu.uagrm.nexomrp.saas.repository.AjustePlataformaRepository;

/**
 * Ajustes que el Super Admin cambia sin desplegar. Mientras no se guarde uno, vale el del entorno; las
 * claves y contraseñas siguen en los secretos del despliegue: aquí solo se muestra si están configuradas.
 */
@Service
@Transactional(readOnly = true)
public class AjustesPlataformaService {

    private static final String BANCO = "cobro.banco";
    private static final String CUENTA = "cobro.cuenta";
    private static final String TITULAR = "cobro.titular";
    private static final String APROBAR_COMPROBANTES = "cobro.aprobar_comprobantes";
    private static final String REGISTRO_ABIERTO = "registro.abierto";
    private static final String AVISO_TEXTO = "aviso.texto";
    private static final String AVISO_TIPO = "aviso.tipo";
    private static final String CORREO_SOPORTE = "soporte.correo";
    private static final String EN_SECRETOS = "Se cambia en los secretos del despliegue (Secret Manager).";

    private final AjustePlataformaRepository ajustes;
    private final StripePaymentService stripe;
    private final String bancoPorDefecto;
    private final String cuentaPorDefecto;
    private final String titularPorDefecto;
    private final String moneda;
    private final String iaEndpoint;
    private final String iaClave;
    private final String iaModelo;
    private final String correoHost;
    private final String almacenamiento;
    private final String claveBitacora;
    private final String tokenRespaldos;

    public AjustesPlataformaService(
            AjustePlataformaRepository ajustes,
            StripePaymentService stripe,
            @Value("${saas.pagos.banco:Banco Mercantil Santa Cruz}") String bancoPorDefecto,
            @Value("${saas.pagos.cuenta:1000-4567890123}") String cuentaPorDefecto,
            @Value("${saas.pagos.titular:Nexo MRP S.R.L.}") String titularPorDefecto,
            @Value("${stripe.currency:USD}") String moneda,
            @Value("${app.asistente-ia.endpoint:}") String iaEndpoint,
            @Value("${app.asistente-ia.api-key:}") String iaClave,
            @Value("${app.asistente-ia.modelo:}") String iaModelo,
            @Value("${spring.mail.host:}") String correoHost,
            @Value("${app.almacenamiento.proveedor:local}") String almacenamiento,
            @Value("${app.auditoria.clave:}") String claveBitacora,
            @Value("${app.respaldos.token-programador:}") String tokenRespaldos) {
        this.ajustes = ajustes;
        this.stripe = stripe;
        this.bancoPorDefecto = bancoPorDefecto;
        this.cuentaPorDefecto = cuentaPorDefecto;
        this.titularPorDefecto = titularPorDefecto;
        this.moneda = moneda;
        this.iaEndpoint = iaEndpoint;
        this.iaClave = iaClave;
        this.iaModelo = iaModelo;
        this.correoHost = correoHost;
        this.almacenamiento = almacenamiento;
        this.claveBitacora = claveBitacora;
        this.tokenRespaldos = tokenRespaldos;
    }

    public String banco() {
        return valor(BANCO, bancoPorDefecto);
    }

    public String cuenta() {
        return valor(CUENTA, cuentaPorDefecto);
    }

    public String titular() {
        return valor(TITULAR, titularPorDefecto);
    }

    /** Si un comprobante de QR o transferencia activa la suscripción sin esperar la revisión del Super Admin. */
    public boolean aprobarComprobantes() {
        return Boolean.parseBoolean(valor(APROBAR_COMPROBANTES, "false"));
    }

    public boolean registroAbierto() {
        return Boolean.parseBoolean(valor(REGISTRO_ABIERTO, "true"));
    }

    public PlataformaPublica publica() {
        return new PlataformaPublica(valor(AVISO_TEXTO, ""), valor(AVISO_TIPO, "INFO"), registroAbierto(),
                valor(CORREO_SOPORTE, ""));
    }

    public AjustesResponse leer() {
        AjustesPlataforma actuales = new AjustesPlataforma(banco(), cuenta(), titular(), aprobarComprobantes(),
                registroAbierto(), valor(AVISO_TEXTO, ""), valor(AVISO_TIPO, "INFO"), valor(CORREO_SOPORTE, ""));
        return new AjustesResponse(actuales, moneda.toUpperCase(Locale.ROOT), servicios());
    }

    @Transactional
    public AjustesResponse guardar(AjustesPlataforma nuevos, String usuario) {
        guardar(BANCO, nuevos.banco().trim(), usuario);
        guardar(CUENTA, nuevos.cuenta().trim(), usuario);
        guardar(TITULAR, nuevos.titular().trim(), usuario);
        guardar(APROBAR_COMPROBANTES, String.valueOf(nuevos.aprobarComprobantes()), usuario);
        guardar(REGISTRO_ABIERTO, String.valueOf(nuevos.registroAbierto()), usuario);
        guardar(AVISO_TEXTO, nuevos.avisoTexto() == null ? "" : nuevos.avisoTexto().trim(), usuario);
        guardar(AVISO_TIPO, nuevos.avisoTipo() == null ? "INFO" : nuevos.avisoTipo(), usuario);
        guardar(CORREO_SOPORTE, nuevos.correoSoporte() == null ? "" : nuevos.correoSoporte().trim(), usuario);
        return leer();
    }

    private List<ServicioPlataforma> servicios() {
        var pagos = stripe.obtenerConfiguracion();
        String llave = pagos.publicKey() == null ? "" : pagos.publicKey();
        boolean conStripe = !pagos.simulated() && !llave.isBlank();
        return List.of(
                new ServicioPlataforma("Pagos con tarjeta (Stripe)", conStripe || pagos.simulated(),
                        pagos.simulated() ? "Simulados: no se cobra de verdad"
                                : !conStripe ? "Sin configurar"
                                : llave.startsWith("pk_live") ? "Cobro real" : "Modo de prueba de Stripe",
                        EN_SECRETOS),
                new ServicioPlataforma("Asistente de reportes con IA", !iaEndpoint.isBlank() && !iaClave.isBlank(),
                        !iaEndpoint.isBlank() && !iaClave.isBlank() ? "Modelo " + iaModelo
                                : "Sin clave: responde el intérprete local por palabras clave",
                        EN_SECRETOS),
                new ServicioPlataforma("Correo de recuperación", !correoHost.isBlank(),
                        !correoHost.isBlank() ? "Servidor " + correoHost
                                : "Sin servidor de correo: se usan enlaces de recuperación",
                        EN_SECRETOS),
                new ServicioPlataforma("Almacenamiento de archivos", true,
                        "gcs".equalsIgnoreCase(almacenamiento) ? "Google Cloud Storage" : "Disco local",
                        "Se cambia en las variables del despliegue."),
                new ServicioPlataforma("Copia cifrada de la bitácora", !claveBitacora.isBlank(),
                        !claveBitacora.isBlank() ? "Activa" : "Sin clave: la bitácora queda solo en la base de datos",
                        EN_SECRETOS),
                new ServicioPlataforma("Respaldos automáticos", !tokenRespaldos.isBlank(),
                        !tokenRespaldos.isBlank() ? "Los dispara Cloud Scheduler cada hora"
                                : "Sin token: solo el reloj interno del servidor",
                        EN_SECRETOS));
    }

    private String valor(String clave, String porDefecto) {
        return ajustes.findById(clave).map(AjustePlataforma::getValor).filter(v -> v != null).orElse(porDefecto);
    }

    private void guardar(String clave, String valor, String usuario) {
        AjustePlataforma ajuste = ajustes.findById(clave).orElseGet(() -> new AjustePlataforma(clave));
        ajuste.actualizar(valor, usuario);
        ajustes.save(ajuste);
    }
}
