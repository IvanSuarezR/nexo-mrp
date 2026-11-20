package bo.edu.uagrm.nexomrp_movil

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Bundle
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    private var canal: MethodChannel? = null

    /** Ruta del aviso con el que se abrió la app (si se tocó con la app cerrada); Flutter la pide al arrancar. */
    private var rutaInicial: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        crearCanalDeAlertas()
        rutaInicial = intent?.getStringExtra(EXTRA_RUTA)
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        canal = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "nexomrp/avisos").apply {
            setMethodCallHandler { llamada, resultado ->
                when (llamada.method) {
                    "mostrar" -> {
                        mostrar(
                            llamada.argument<String>("titulo") ?: "NexoMRP",
                            llamada.argument<String>("cuerpo") ?: "",
                            llamada.argument<String>("ruta") ?: "/notificaciones",
                        )
                        resultado.success(true)
                    }
                    "rutaInicial" -> {
                        resultado.success(rutaInicial)
                        rutaInicial = null
                    }
                    // Al cerrar sesión: los avisos de esa cuenta no quedan a la vista de quien entre después.
                    "limpiar" -> {
                        getSystemService(NotificationManager::class.java)?.cancelAll()
                        resultado.success(true)
                    }
                    else -> resultado.notImplemented()
                }
            }
        }
    }

    /** Se tocó un aviso con la app abierta o en segundo plano: Flutter abre la pantalla. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val ruta = intent.getStringExtra(EXTRA_RUTA) ?: return
        canal?.invokeMethod("abrir", ruta)
    }

    /**
     * HU-46: con la app abierta, Firebase entrega el aviso a la app y Android no lo muestra. Lo muestra la app en la
     * bandeja y arriba de la pantalla, igual que con la app cerrada (mismo canal, ícono y color).
     */
    private fun mostrar(titulo: String, cuerpo: String, ruta: String) {
        val abrir = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_RUTA, ruta)
        }
        val id = (titulo + System.currentTimeMillis()).hashCode()
        val alTocar = PendingIntent.getActivity(
            this, id, abrir, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val constructor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CANAL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setPriority(Notification.PRIORITY_HIGH).setDefaults(Notification.DEFAULT_ALL)
        }
        val aviso = constructor
            .setSmallIcon(R.drawable.ic_notificacion)
            .setColor(getColor(R.color.color_avisos))
            .setContentTitle(titulo)
            .setContentText(cuerpo)
            .setStyle(Notification.BigTextStyle().bigText(cuerpo))
            .setAutoCancel(true)
            .setContentIntent(alTocar)
            .build()
        getSystemService(NotificationManager::class.java)?.notify(id, aviso)
    }

    /**
     * HU-46: canal de los avisos push. AndroidManifest.xml lo nombra como canal por defecto de Firebase; con
     * importancia alta el aviso suena y aparece arriba aunque la app esté cerrada.
     */
    private fun crearCanalDeAlertas() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val canal = NotificationChannel(
            CANAL,
            "Alertas de NexoMRP",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Quiebres de stock, excepciones del MRP, compras por aprobar y pagos por verificar"
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(canal)
    }

    private companion object {
        const val CANAL = "nexomrp_alertas"
        const val EXTRA_RUTA = "nexomrp_ruta"
    }
}
