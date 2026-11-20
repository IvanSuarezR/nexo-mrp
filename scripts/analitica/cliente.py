"""Cliente HTTP de la librería: inicia sesión y descarga los reportes. Nunca imprime credenciales ni el token."""
import json
import os
import time
import urllib.error
import urllib.parse
import urllib.request

REINTENTOS = 5
SEGUNDOS_ENTRE_REINTENTOS = 5
ESTADOS_PASAJEROS = (429, 502, 503, 504)


class ErrorNexo(Exception):
    """La API rechazó la petición o no se pudo completar."""

    def __init__(self, mensaje, estado=None):
        super().__init__(mensaje)
        self.estado = estado


def _explicacion(estado, ruta, detalle):
    if estado == 401:
        return 'El correo o la clave no son válidos.' if ruta == '/api/auth/login' else 'La sesión ya no es válida.'
    if estado == 402:
        return 'La empresa de esta cuenta no tiene una suscripción activa.'
    if estado == 403:
        return ('Esta cuenta no puede consultar este reporte. Hace falta una cuenta de empresa (no la del Super Admin) '
                'con el permiso correspondiente y un plan que incluya el módulo.')
    return f'{ruta} respondió {estado}: {detalle}'


class ClienteNexo:
    """Una sesión contra la API de NexoMRP.

    El servidor saca la empresa del token de la cuenta que inicia sesión, así que los datos son siempre los de esa
    empresa: la librería no recibe ni envía un identificador de empresa.
    """

    def __init__(self, url, email, clave, abrir=urllib.request.urlopen, dormir=time.sleep):
        self.url = url.rstrip('/')
        self.email = email
        self._clave = clave
        self._token = None
        self._abrir = abrir
        self._dormir = dormir

    @classmethod
    def desde_entorno(cls, entorno=os.environ):
        """Lee NEXOMRP_URL, NEXOMRP_EMAIL y NEXOMRP_PASSWORD."""
        faltan = [nombre for nombre in ('NEXOMRP_URL', 'NEXOMRP_EMAIL', 'NEXOMRP_PASSWORD') if not entorno.get(nombre)]
        if faltan:
            raise ErrorNexo('Faltan variables de entorno: ' + ', '.join(faltan))
        return cls(entorno['NEXOMRP_URL'], entorno['NEXOMRP_EMAIL'], entorno['NEXOMRP_PASSWORD'])

    def _enviar(self, metodo, ruta, parametros, cuerpo, con_token):
        direccion = self.url + ruta
        if parametros:
            direccion += '?' + urllib.parse.urlencode(parametros)
        datos = json.dumps(cuerpo).encode('utf-8') if cuerpo is not None else None
        peticion = urllib.request.Request(direccion, data=datos, method=metodo)
        if datos is not None:
            peticion.add_header('Content-Type', 'application/json')
        if con_token:
            peticion.add_header('Authorization', 'Bearer ' + self._token)
        for intento in range(REINTENTOS + 1):
            ultimo = intento == REINTENTOS
            try:
                with self._abrir(peticion, timeout=240) as respuesta:
                    return respuesta.read()
            except urllib.error.HTTPError as error:
                with error:
                    if error.code not in ESTADOS_PASAJEROS or ultimo:
                        detalle = error.read()[:300].decode('utf-8', 'replace')
                        raise ErrorNexo(_explicacion(error.code, ruta, detalle), error.code) from None
            except (urllib.error.URLError, TimeoutError, ConnectionError) as error:
                if ultimo:
                    raise ErrorNexo(f'No se pudo conectar con {self.url}: {error}') from None
            self._dormir(SEGUNDOS_ENTRE_REINTENTOS * (intento + 1))
        raise AssertionError('el ciclo de reintentos siempre devuelve o lanza')

    def entrar(self):
        crudo = self._enviar('POST', '/api/auth/login', None, {'email': self.email, 'password': self._clave}, False)
        self._token = json.loads(crudo)['accessToken']

    def pedir(self, metodo, ruta, parametros=None, cuerpo=None):
        """Devuelve los bytes de la respuesta. Inicia sesión si hace falta y la renueva una vez si venció."""
        if self._token is None:
            self.entrar()
        try:
            return self._enviar(metodo, ruta, parametros, cuerpo, True)
        except ErrorNexo as error:
            if error.estado != 401:
                raise
        self.entrar()
        return self._enviar(metodo, ruta, parametros, cuerpo, True)

    def pedir_json(self, ruta, parametros=None):
        return json.loads(self.pedir('GET', ruta, parametros))
