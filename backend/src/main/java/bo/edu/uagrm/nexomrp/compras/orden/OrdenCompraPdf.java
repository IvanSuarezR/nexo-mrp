package bo.edu.uagrm.nexomrp.compras.orden;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import bo.edu.uagrm.nexomrp.common.Formato;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;

/** Sp3-12: la orden de compra en PDF, para enviarla al proveedor. Fechas y números como en Bolivia. */
@Component
public class OrdenCompraPdf {

    private static final Color TINTA = new Color(15, 23, 42);
    private static final Color GRIS = new Color(100, 116, 139);
    private static final Color CABECERA = new Color(51, 65, 85);
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(OrdenCompraService.ZONA_NEGOCIO);

    private final OrdenCompraService service;
    private final EmpresaRepository empresas;

    public OrdenCompraPdf(OrdenCompraService service, EmpresaRepository empresas) {
        this.service = service;
        this.empresas = empresas;
    }

    @Transactional(readOnly = true)
    public byte[] generar(Long id) {
        OrdenCompra o = service.buscar(id);
        String moneda = service.moneda();
        var empresa = empresas.findById(TenantContext.requireTenantId()).orElse(null);
        Font titulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, TINTA);
        Font negrita = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, TINTA);
        Font normal = FontFactory.getFont(FontFactory.HELVETICA, 9, TINTA);
        Font tenue = FontFactory.getFont(FontFactory.HELVETICA, 8, GRIS);
        Font encabezado = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);

        try (ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, salida);
            doc.open();

            if (empresa != null) {
                doc.add(new Paragraph(empresa.getRazonSocial(), negrita));
                doc.add(new Paragraph("NIT " + empresa.getNit()
                        + (empresa.getCiudad() != null ? " · " + empresa.getCiudad() : "")
                        + (empresa.getTelefono() != null ? " · " + empresa.getTelefono() : ""), tenue));
            }
            Paragraph cabecera = new Paragraph("Orden de compra " + o.getCodigo(), titulo);
            cabecera.setSpacingBefore(12);
            cabecera.setSpacingAfter(8);
            doc.add(cabecera);

            PdfPTable datos = new PdfPTable(new float[] {1.2f, 2.8f, 1.2f, 2.8f});
            datos.setWidthPercentage(100);
            dato(datos, "Proveedor", o.getProveedor().getRazonSocial(), negrita, normal);
            dato(datos, "Estado", estado(o.getEstado()), negrita, normal);
            dato(datos, "Contacto", texto(o.getProveedor().getContacto()) + " " + texto(o.getProveedor().getTelefono()),
                    negrita, normal);
            dato(datos, "Correo", texto(o.getProveedor().getEmail()), negrita, normal);
            dato(datos, "Emisión", Formato.fecha(o.getFechaEmision()), negrita, normal);
            dato(datos, "Entrega", Formato.fecha(o.getFechaEntrega()), negrita, normal);
            dato(datos, "Elaboró", texto(o.getCreadoPor()), negrita, normal);
            dato(datos, "Aprobó", o.getAprobadoPor() != null && o.getFechaAprobacion() != null
                    && o.getEstado() != EstadoOrdenCompra.RECHAZADA
                    ? o.getAprobadoPor() + " · " + FECHA_HORA.format(o.getFechaAprobacion()) : "Pendiente", negrita, normal);
            doc.add(datos);

            PdfPTable tabla = new PdfPTable(new float[] {1.4f, 3.6f, 1.0f, 1.3f, 1.4f, 1.5f});
            tabla.setWidthPercentage(100);
            tabla.setSpacingBefore(14);
            for (String h : new String[] {"Código", "Artículo", "Unidad", "Cantidad", "Precio (" + moneda + ")",
                    "Importe (" + moneda + ")"}) {
                PdfPCell celda = new PdfPCell(new Phrase(h, encabezado));
                celda.setBackgroundColor(CABECERA);
                celda.setPadding(5);
                tabla.addCell(celda);
            }
            for (OrdenCompraLinea l : o.getLineas()) {
                celda(tabla, l.getArticulo().getCodigo(), normal, Element.ALIGN_LEFT);
                celda(tabla, l.getArticulo().getDescripcion(), normal, Element.ALIGN_LEFT);
                celda(tabla, l.getArticulo().getUnidadMedida() != null ? l.getArticulo().getUnidadMedida().getSimbolo()
                        : "-", normal, Element.ALIGN_CENTER);
                celda(tabla, Formato.numero(l.getCantidad()), normal, Element.ALIGN_RIGHT);
                celda(tabla, Formato.importe(l.getPrecioUnitario()), normal, Element.ALIGN_RIGHT);
                celda(tabla, Formato.importe(l.importe()), normal, Element.ALIGN_RIGHT);
            }
            PdfPCell total = new PdfPCell(new Phrase("Total", negrita));
            total.setColspan(5);
            total.setHorizontalAlignment(Element.ALIGN_RIGHT);
            total.setPadding(5);
            tabla.addCell(total);
            celda(tabla, Formato.importe(o.total()) + " " + moneda, negrita, Element.ALIGN_RIGHT);
            doc.add(tabla);

            if (o.getObservaciones() != null) {
                Paragraph obs = new Paragraph("Observaciones: " + o.getObservaciones(), normal);
                obs.setSpacingBefore(10);
                doc.add(obs);
            }
            Paragraph pie = new Paragraph("Generado por NexoMRP el "
                    + FECHA_HORA.format(java.time.Instant.now()) + ".", tenue);
            pie.setSpacingBefore(18);
            doc.add(pie);
            doc.close();
            return salida.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo generar el PDF de la orden " + o.getCodigo(), e);
        }
    }

    private static void dato(PdfPTable tabla, String etiqueta, String valor, Font negrita, Font normal) {
        PdfPCell a = new PdfPCell(new Phrase(etiqueta, negrita));
        PdfPCell b = new PdfPCell(new Phrase(valor, normal));
        a.setBorder(0);
        b.setBorder(0);
        a.setPadding(3);
        b.setPadding(3);
        tabla.addCell(a);
        tabla.addCell(b);
    }

    private static void celda(PdfPTable tabla, String texto, Font fuente, int alineacion) {
        PdfPCell c = new PdfPCell(new Phrase(texto, fuente));
        c.setHorizontalAlignment(alineacion);
        c.setPadding(4);
        tabla.addCell(c);
    }

    private static String texto(String valor) {
        return valor == null ? "" : valor;
    }

    private static String estado(EstadoOrdenCompra estado) {
        String texto = OrdenCompraService.etiqueta(estado);
        return Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }
}
