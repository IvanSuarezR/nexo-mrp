"""Borra los artefactos viejos de GitHub Actions de nexo-mrp; deja el más reciente de cada tipo.

No toca el código, los despliegues, los registros de las corridas ni la app instalada. Lo borrado no se recupera.
Uso:  python scripts/limpiar-artefactos.py            borra
      python scripts/limpiar-artefactos.py --simular  solo muestra lo que borraría
"""
import json
import subprocess
import sys

REPO = 'IvanSuarezR/nexo-mrp'


def gh(*args):
    r = subprocess.run(['gh', 'api', *args], capture_output=True, text=True, encoding='utf-8')
    if r.returncode:
        raise SystemExit(f'gh falló: {r.stderr.strip()[:200]}')
    return r.stdout


artefactos, pagina = [], 1
while True:
    lote = json.loads(gh(f'repos/{REPO}/actions/artifacts?per_page=100&page={pagina}'))['artifacts']
    artefactos += [a for a in lote if not a['expired']]
    if len(lote) < 100:
        break
    pagina += 1

artefactos.sort(key=lambda a: a['created_at'], reverse=True)
vistos, conservar, borrar = set(), [], []
for a in artefactos:
    if a['name'] in vistos:
        borrar.append(a)
    else:
        vistos.add(a['name'])
        conservar.append(a)

mb = lambda lista: sum(a['size_in_bytes'] for a in lista) / 1024 / 1024
print(f'Se conservan {len(conservar)} ({mb(conservar):.0f} MB):')
for a in conservar:
    print(f"  {a['name']}, del {a['created_at'][:10]} ({a['size_in_bytes'] / 1024 / 1024:.0f} MB)")
print(f'Se borran {len(borrar)} ({mb(borrar):.0f} MB).')
if '--simular' in sys.argv:
    print('Simulación: no se borró nada.')
    raise SystemExit
fallos = 0
for i, a in enumerate(borrar, 1):
    try:
        gh('-X', 'DELETE', f"repos/{REPO}/actions/artifacts/{a['id']}")
    except SystemExit as error:
        fallos += 1
        print(error)
    if i % 20 == 0:
        print(f'  {i} de {len(borrar)}...')
print(f'Listo: borrados {len(borrar) - fallos}, con error {fallos}. GitHub tarda de 6 a 12 horas en actualizar el uso.')
