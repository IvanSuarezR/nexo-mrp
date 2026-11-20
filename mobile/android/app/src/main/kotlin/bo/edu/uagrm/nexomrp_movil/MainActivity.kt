package bo.edu.uagrm.nexomrp_movil

import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.os.Bundle
import io.flutter.embedding.android.FlutterActivity

class MainActivity : FlutterActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        crearCanalDeAlertas()
    }

    /**
     * HU-46: canal de los avisos push. AndroidManifest.xml lo nombra como canal por defecto de Firebase; con
     * importancia alta el aviso suena y aparece arriba aunque la app esté cerrada.
     */
    private fun crearCanalDeAlertas() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val canal = NotificationChannel(
            "nexomrp_alertas",
            "Alertas de NexoMRP",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Quiebres de stock, excepciones del MRP y compras por aprobar"
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(canal)
    }
}
