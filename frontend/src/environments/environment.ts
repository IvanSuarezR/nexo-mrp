// Build de producción. El frontend y el backend comparten origen: nginx reenvía /api/ y /actuator/ al
// backend (frontend/nginx.conf), así que las rutas van sin servidor. ng serve usa
// environment.development.ts.
export const environment = {
  production: true,
  apiUrl: '',
  // Clave pública de Stripe Sandbox (pk_test_...). Pegue aquí la suya.
  stripePublicKey: 'pk_test_placeholder',
};
