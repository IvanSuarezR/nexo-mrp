import 'package:flutter_test/flutter_test.dart';
import 'package:nexomrp_movil/widgets/comunes.dart';

void main() {
  test('las cantidades se leen como en Bolivia', () {
    expect(formatoCantidad(24667.05), '24.667,05');
    expect(formatoCantidad(1000), '1.000');
    expect(formatoCantidad(12.5), '12,5');
    expect(formatoCantidad(0.125), '0,125');
    expect(formatoCantidad(-1500.5), '-1.500,5');
    expect(formatoTotal(25018.9562), '25.018,96');
    expect(etiqueta('CRITICA'), 'Crítica');
    expect(etiqueta('ADVERTENCIA'), 'Advertencia');
    expect(formatoTotal(24657.05), '24.657,05');
  });

  test('en un campo van sin separador de miles, para poder editarlas', () {
    expect(cantidadEditable(24667.05), '24667.05');
    expect(cantidadEditable(12), '12');
  });
}
