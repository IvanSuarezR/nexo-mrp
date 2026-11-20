import { nombreNatural } from './qbe-estado';

describe('nombreNatural', () => {
  it('nombra el campo como en una frase, con las siglas en mayúsculas', () => {
    expect(nombreNatural('Nombre Almacén')).toBe('almacén');
    expect(nombreNatural('Nombre de Cliente')).toBe('cliente');
    expect(nombreNatural('Descripción Artículo')).toBe('artículo');
    expect(nombreNatural('Descripción')).toBe('descripción');
    expect(nombreNatural('Cantidad Disponible')).toBe('cantidad disponible');
    expect(nombreNatural('Clase ABC')).toBe('clase ABC');
  });
});
