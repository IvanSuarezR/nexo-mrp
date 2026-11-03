"""Cliente HTTP de la carga de demostración: reintenta, renueva la sesión y nunca imprime credenciales."""
import json
import time
import urllib.error
import urllib.request
import uuid

REINTENTOS_SERVIDOR = 8
REINTENTOS_LIMITE = 10
SEGUNDOS_ENTRE_INICIOS_DE_SESION = 2.3


class ErrorApi(Exception):
    def __init__(self, metodo, ruta, estado, detalle):
        super().__init__(f'{metodo} {ruta} -> HTTP {estado}: {detalle}')
        self.estado = estado
        self.detalle = detalle


def lista(respuesta):
    """Las listas de la API vienen sueltas o dentro de una página."""
    if isinstance(respuesta, dict):
        for clave in ('content', 'items', 'datos'):
            if isinstance(respuesta.get(clave), list):
                return respuesta[clave]
    return respuesta if isinstance(respuesta, list) else []


class Servidor:
    def __init__(self, base):
        self.base = base.rstrip('/')
        self.llamadas = 0
        self.sesiones = {}
        self.ultimo_inicio = 0

    def _enviar(self, metodo, ruta, datos, tipo, token):
        peticion = urllib.request.Request(self.base + ruta, data=datos, method=metodo)
        if tipo:
            peticion.add_header('Content-Type', tipo)
        if token:
            peticion.add_header('Authorization', 'Bearer ' + token)
        with urllib.request.urlopen(peticion, timeout=240) as respuesta:
            texto = respuesta.read()
            return respuesta.status, json.loads(texto) if texto else None

    def pedir(self, metodo, ruta, cuerpo=None, token=None, datos=None, tipo='application/json'):
        """Devuelve (estado, respuesta). Reintenta si el servidor está despertando o limita la frecuencia."""
        contenido = datos if datos is not None else (json.dumps(cuerpo).encode() if cuerpo is not None else None)
        caidas = limites = 0
        while True:
            self.llamadas += 1
            try:
                return self._enviar(metodo, ruta, contenido, tipo, token)
            except urllib.error.HTTPError as error:
                detalle = error.read()[:400].decode('utf-8', 'replace')
                if error.code == 429 and limites < REINTENTOS_LIMITE:
                    limites += 1
                    time.sleep(12)
                    continue
                if error.code in (502, 503, 504) and caidas < REINTENTOS_SERVIDOR:
                    caidas += 1
                    time.sleep(5 * caidas)
                    continue
                return error.code, detalle
            except (urllib.error.URLError, TimeoutError, ConnectionError) as error:
                if caidas >= REINTENTOS_SERVIDOR:
                    raise ErrorApi(metodo, ruta, 0, str(error)) from None
                caidas += 1
                time.sleep(5 * caidas)

    def esperar(self):
        """Cloud Run puede estar apagado (mínimo 0 instancias): espera hasta que responda."""
        for _ in range(30):
            estado, _ = self.pedir('GET', '/actuator/health')
            if estado == 200:
                return
            time.sleep(6)
        raise SystemExit('El backend no respondió a /actuator/health.')

    def pausar_inicio_de_sesion(self):
        espera = self.ultimo_inicio + SEGUNDOS_ENTRE_INICIOS_DE_SESION - time.time()
        if espera > 0:
            time.sleep(espera)
        self.ultimo_inicio = time.time()

    def sesion(self, email, clave):
        """Una sesión por cuenta durante toda la carga: el inicio de sesión tiene límite de frecuencia."""
        clave_sesion = email.lower()
        if clave_sesion not in self.sesiones:
            self.sesiones[clave_sesion] = Sesion(self, email, clave)
        return self.sesiones[clave_sesion]


class Sesion:
    def __init__(self, servidor, email, clave):
        self.servidor = servidor
        self.email = email
        self._clave = clave
        self._token = None

    def entrar(self):
        self.servidor.pausar_inicio_de_sesion()
        estado, cuerpo = self.servidor.pedir('POST', '/api/auth/login', {'email': self.email, 'password': self._clave})
        if estado != 200 or not isinstance(cuerpo, dict):
            raise ErrorApi('POST', '/api/auth/login', estado, f'no se pudo iniciar sesión con {self.email}')
        self._token = cuerpo['accessToken']
        return cuerpo

    def puede_entrar(self):
        try:
            self.entrar()
            return True
        except ErrorApi:
            return False

    def _pedir(self, metodo, ruta, cuerpo, datos=None, tipo='application/json'):
        if self._token is None:
            self.entrar()
        estado, respuesta = self.servidor.pedir(metodo, ruta, cuerpo, self._token, datos, tipo)
        if estado == 401:
            self.entrar()
            estado, respuesta = self.servidor.pedir(metodo, ruta, cuerpo, self._token, datos, tipo)
        return estado, respuesta

    def llamar(self, metodo, ruta, cuerpo=None, permitir=()):
        """Devuelve la respuesta; los estados de `permitir` se devuelven como None en vez de fallar."""
        estado, respuesta = self._pedir(metodo, ruta, cuerpo)
        if 200 <= estado < 300:
            return respuesta
        if estado in permitir:
            return None
        raise ErrorApi(metodo, ruta, estado, respuesta)

    def listar(self, ruta):
        return lista(self.llamar('GET', ruta))

    def subir(self, ruta, nombre_archivo, tipo_archivo, contenido, permitir=()):
        """Envía un archivo como multipart/form-data con el campo `file`."""
        frontera = uuid.uuid4().hex
        datos = (f'--{frontera}\r\nContent-Disposition: form-data; name="file"; filename="{nombre_archivo}"\r\n'
                 f'Content-Type: {tipo_archivo}\r\n\r\n').encode() + contenido + f'\r\n--{frontera}--\r\n'.encode()
        estado, respuesta = self._pedir('POST', ruta, None, datos, f'multipart/form-data; boundary={frontera}')
        if 200 <= estado < 300:
            return respuesta
        if estado in permitir:
            return None
        raise ErrorApi('POST', ruta, estado, respuesta)
