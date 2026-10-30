"""Lee la bitácora cifrada de NexoMRP (HU-50): descarga, descifra y verifica la cadena de hashes.

Cada archivo del bucket tiene una línea por registro: "v1:" + Base64(nonce 12 bytes | cifrado | etiqueta),
cifrada con AES-256-GCM. Cada registro guarda el hash SHA-256 del anterior de su cadena (una por
empresa y otra para la plataforma), así se detecta si falta o se alteró un registro.

Requisitos:  pip install -r scripts/requirements-bitacora.txt
Clave:       variable BITACORA_CLAVE (Base64 de 32 bytes) o --clave-archivo con la clave.

Ejemplos:
  # Descargar del bucket la cadena de la empresa 1 y mostrarla
  python scripts/leer-bitacora.py --bucket grupo8-mrp-bitacora --cadena empresa-1
  # Leer una carpeta ya descargada y exportar a CSV solo los accesos denegados
  python scripts/leer-bitacora.py --carpeta ./bitacora --operacion ACCESO_DENEGADO --csv salida.csv
"""
import argparse
import base64
import csv
import hashlib
import json
import os
import subprocess
import sys
import tempfile
from pathlib import Path

try:
    from cryptography.hazmat.primitives.ciphers.aead import AESGCM
except ImportError:
    sys.exit("Falta la librería 'cryptography': pip install -r scripts/requirements-bitacora.txt")

GENESIS = "0" * 64
SEPARADOR = "\u001f"
CAMPOS_HASH = ["idEmpresa", "usuario", "fecha", "ip", "agente", "metodo", "ruta", "operacion", "accion",
               "entidad", "idEntidad", "resultado", "datos"]


def cargar_clave(args):
    if args.clave_archivo:
        valor = Path(args.clave_archivo).read_text(encoding="utf-8").strip()
    else:
        valor = os.environ.get("BITACORA_CLAVE", "").strip()
    if not valor:
        sys.exit("Indica la clave con BITACORA_CLAVE o --clave-archivo.")
    clave = base64.b64decode(valor)
    if len(clave) != 32:
        sys.exit("La clave debe tener 32 bytes (AES-256) codificados en Base64.")
    return AESGCM(clave)


def descargar(bucket, cadena, destino):
    origen = f"gs://{bucket}/{cadena}/**" if cadena else f"gs://{bucket}/**"
    print(f"Descargando {origen} ...", file=sys.stderr)
    gcloud = "gcloud.cmd" if os.name == "nt" else "gcloud"
    subprocess.run([gcloud, "storage", "cp", "--recursive", origen, str(destino)], check=True)


def descifrar(aes, linea):
    if not linea.startswith("v1:"):
        raise ValueError("formato desconocido")
    datos = base64.b64decode(linea[3:])
    return json.loads(aes.decrypt(datos[:12], datos[12:], None).decode("utf-8"))


def leer_registros(aes, carpeta):
    registros, ilegibles = [], 0
    for archivo in sorted(Path(carpeta).rglob("*.log")):
        for numero, linea in enumerate(archivo.read_text(encoding="utf-8").splitlines(), 1):
            if not linea.strip():
                continue
            try:
                registros.append(descifrar(aes, linea.strip()))
            except Exception:
                ilegibles += 1
                print(f"Línea ilegible (clave incorrecta o alterada): {archivo.name}:{numero}", file=sys.stderr)
    registros.sort(key=lambda r: r["id"])
    # Si el backend se cae justo después de escribir un archivo, ese tramo se vuelve a copiar: las copias
    # idénticas se descartan. Dos versiones distintas de un mismo registro se conservan y la verificación
    # las marca.
    unicos, vistos = [], set()
    for r in registros:
        clave = (r["id"], r.get("hash"))
        if clave not in vistos:
            vistos.add(clave)
            unicos.append(r)
    return unicos, ilegibles


def valor(registro, campo):
    v = registro.get(campo)
    return "" if v is None else str(v)


def calcular_hash(anterior, registro):
    partes = [anterior] + [valor(registro, c) for c in CAMPOS_HASH]
    return hashlib.sha256(SEPARADOR.join(partes).encode("utf-8")).hexdigest()


def verificar(registros):
    """Verifica cada cadena por separado. Devuelve una lista de problemas encontrados."""
    problemas, cadenas = [], {}
    for r in registros:
        cadenas.setdefault(r.get("idEmpresa"), []).append(r)
    for empresa, lista in cadenas.items():
        nombre = "plataforma" if empresa is None else f"empresa {empresa}"
        anterior = lista[0]["hashAnterior"]
        if anterior != GENESIS:
            problemas.append(f"{nombre}: los archivos empiezan en el registro {lista[0]['id']}; "
                             "se verifica desde ahí (faltan archivos anteriores o se leyó un tramo).")
        for r in lista:
            if r["hashAnterior"] != anterior:
                problemas.append(f"{nombre}: el registro {r['id']} no apunta al anterior (falta o se alteró uno).")
            if calcular_hash(r["hashAnterior"], r) != r["hash"]:
                problemas.append(f"{nombre}: el registro {r['id']} fue modificado.")
            anterior = r["hash"]
    return problemas


def filtrar(registros, args):
    for r in registros:
        if args.usuario and args.usuario.lower() not in valor(r, "usuario").lower():
            continue
        if args.operacion and valor(r, "operacion") != args.operacion.upper():
            continue
        if args.ip and not valor(r, "ip").startswith(args.ip):
            continue
        if args.desde and valor(r, "fecha")[:10] < args.desde:
            continue
        if args.hasta and valor(r, "fecha")[:10] > args.hasta:
            continue
        yield r


def main():
    for flujo in (sys.stdout, sys.stderr):
        flujo.reconfigure(encoding="utf-8")
    p = argparse.ArgumentParser(description="Lee y verifica la bitácora cifrada de NexoMRP.")
    origen = p.add_mutually_exclusive_group(required=True)
    origen.add_argument("--bucket", help="bucket de GCS (usa gcloud con tu sesión)")
    origen.add_argument("--carpeta", help="carpeta local con los archivos .log")
    p.add_argument("--cadena", help="empresa-<id> o plataforma (solo con --bucket)")
    p.add_argument("--clave-archivo", help="archivo con la clave en Base64")
    p.add_argument("--usuario")
    p.add_argument("--operacion", help="CREAR, ACTUALIZAR, ELIMINAR, INICIO_SESION, ACCESO_DENEGADO...")
    p.add_argument("--ip")
    p.add_argument("--desde", help="AAAA-MM-DD")
    p.add_argument("--hasta", help="AAAA-MM-DD")
    p.add_argument("--csv", help="exporta el resultado a CSV")
    p.add_argument("--json", action="store_true", help="imprime JSON en lugar de tabla")
    args = p.parse_args()

    aes = cargar_clave(args)
    with tempfile.TemporaryDirectory() as temporal:
        carpeta = args.carpeta
        if args.bucket:
            descargar(args.bucket, args.cadena, temporal)
            carpeta = temporal
        registros, ilegibles = leer_registros(aes, carpeta)

    problemas = verificar(registros)
    seleccion = list(filtrar(registros, args))
    if args.csv:
        with open(args.csv, "w", newline="", encoding="utf-8") as salida:
            escritor = csv.DictWriter(salida, fieldnames=["id"] + CAMPOS_HASH + ["hashAnterior", "hash"])
            escritor.writeheader()
            escritor.writerows(seleccion)
        print(f"{len(seleccion)} registros exportados a {args.csv}", file=sys.stderr)
    elif args.json:
        print(json.dumps(seleccion, ensure_ascii=False, indent=2))
    else:
        for r in seleccion:
            print(f"{r['id']:>7}  {valor(r, 'fecha')[:19]}  {valor(r, 'usuario')[:28]:<28}  {valor(r, 'ip'):<15}  "
                  f"{valor(r, 'operacion'):<22} {valor(r, 'metodo'):<6} {valor(r, 'ruta')[:40]:<40} {valor(r, 'resultado')}")

    print(f"\nRegistros leídos: {len(registros)} · mostrados: {len(seleccion)} · líneas ilegibles: {ilegibles}",
          file=sys.stderr)
    if problemas or ilegibles:
        print("CADENA CON PROBLEMAS:", file=sys.stderr)
        for problema in problemas:
            print(" - " + problema, file=sys.stderr)
        sys.exit(2)
    print("Cadena de hashes íntegra.", file=sys.stderr)


if __name__ == "__main__":
    main()
