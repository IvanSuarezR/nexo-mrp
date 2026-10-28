import { FeatureItem, BenefitItem, FaqItem } from './landing.models';

export const FEATURES_DATA: FeatureItem[] = [
  {
    icon: 'pi-box',
    title: 'Inventario',
    description: 'Controla tus existencias por almacén, ubicación y lote.'
  },
  {
    icon: 'pi-sitemap',
    title: 'Materiales (BOM)',
    description: 'Gestiona las estructuras de productos y sus componentes.'
  },
  {
    icon: 'pi-calendar',
    title: 'Planificación',
    description: 'Calcula necesidades y programa tu producción.'
  },
  {
    icon: 'pi-shopping-cart',
    title: 'Compras',
    description: 'Optimiza tus adquisiciones y proveedores.'
  },
  {
    icon: 'pi-cog',
    title: 'Producción',
    description: 'Da seguimiento a tus órdenes y recursos.'
  },
  {
    icon: 'pi-chart-bar',
    title: 'Reportes y auditoría',
    description: 'Toma decisiones con datos reales y trazabilidad completa.'
  }
];

export const BENEFITS_DATA: BenefitItem[] = [
  {
    icon: 'pi-bolt',
    title: 'Mayor eficiencia operativa',
    description: 'Reduce tiempos y elimina reprocesos.'
  },
  {
    icon: 'pi-chart-line',
    title: 'Escalabilidad',
    description: 'Crece con tu empresa, sin límites.'
  },
  {
    icon: 'pi-wallet',
    title: 'Menor costo de inventario',
    description: 'Evita quiebres y sobrestock.'
  },
  {
    icon: 'pi-mobile',
    title: 'Acceso desde cualquier lugar',
    description: 'Web y móvil, siempre disponible.'
  },
  {
    icon: 'pi-shield',
    title: 'Trazabilidad completa',
    description: 'Desde la materia prima hasta el producto final.'
  },
  {
    icon: 'pi-headphones',
    title: 'Soporte especializado',
    description: 'Te acompañamos en todo el proceso.'
  }
];

export const FAQ_DATA: FaqItem[] = [
  {
    pregunta: '¿Qué es un sistema MRP?',
    respuesta: 'Es una herramienta de planificación de requerimientos de materiales que calcula qué insumos comprar, cuántos y en qué fecha para cumplir con tus órdenes de producción sin sobrestock.'
  },
  {
    pregunta: '¿Cómo funciona el multitenancy?',
    respuesta: 'Cada empresa registrada opera en un entorno lógico independiente, con separación estricta de base de datos, usuarios, catálogos y políticas de inventario.'
  },
  {
    pregunta: '¿Puedo personalizar los reportes?',
    respuesta: 'Sí, puedes filtrar por corrida MRP, código de artículo, criticidad y exportar los resultados detallados a Excel o PDF.'
  },
  {
    pregunta: '¿Qué métodos de pago aceptan?',
    respuesta: 'Aceptamos pagos directos mediante código QR simple, transferencia bancaria y tarjeta de débito o crédito.'
  }
];
