// Cuentas de ejemplo de las pruebas locales. El archivo sale de: python -m demo.cuentas > cuentas.json (ver recorrido.mjs).
import fs from 'node:fs';

const CUENTAS = JSON.parse(fs.readFileSync(process.env.E2E_CUENTAS ?? 'cuentas.json', 'utf8'));

export const deMuebles = (rol) => {
  const fila = CUENTAS.find((c) => c.empresa.startsWith('Muebles') && c.rol === rol);
  if (!fila) throw new Error(`No hay cuenta de ${rol} en Muebles Chiquitanos: revisa cuentas.json.`);
  return fila;
};
