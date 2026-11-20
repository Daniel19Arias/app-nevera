package informe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.activation.DataHandler;
import jakarta.activation.FileDataSource;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;

import java.io.File;
import java.io.FileOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Locale;
import java.util.Properties;

/** Genera el informe mensual (.docx) con Apache POI y lo envia por correo. */
public class Main {

    private static final String[] MESES = {"enero", "febrero", "marzo", "abril", "mayo", "junio", "julio",
            "agosto", "septiembre", "octubre", "noviembre", "diciembre"};

    public static void main(String[] args) throws Exception {
        String arg = null;
        boolean enviar = true;
        for (String a : args) {
            if (a.equals("--sin-enviar")) enviar = false;
            else if (!a.isBlank()) arg = a.trim();
        }
        YearMonth mes = arg != null ? YearMonth.parse(arg) : YearMonth.now().minusMonths(1);

        JsonObject datos = obtenerDatos(mes);
        String nombreMes = MESES[mes.getMonthValue() - 1] + " " + mes.getYear();
        File docx = new File("Informe-" + mes + ".docx");
        generarWord(datos, nombreMes, docx);
        System.out.println("Generado " + docx.getAbsolutePath());

        if (enviar) {
            enviarCorreo(docx, nombreMes, datos);
            System.out.println("Correo enviado");
        }
    }

    // ---------- datos ----------

    private static String env(String nombre) {
        String v = System.getenv(nombre);
        if (v == null || v.isBlank()) throw new IllegalStateException("Falta la variable " + nombre);
        return v.trim();
    }

    private static JsonObject obtenerDatos(YearMonth mes) throws Exception {
        String url = env("SUPABASE_URL").replaceAll("/+$", "") + "/rest/v1/rpc/datos_informe_mensual";
        String anon = env("SUPABASE_ANON_KEY");
        JsonObject cuerpo = new JsonObject();
        cuerpo.addProperty("p_mes", mes.atDay(1).toString());
        cuerpo.addProperty("p_clave", env("INFORME_CLAVE"));
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .header("apikey", anon)
                .header("Authorization", "Bearer " + anon)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo.toString(), StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> resp = HttpClient.newHttpClient().send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() / 100 != 2) {
            throw new IllegalStateException("Supabase respondió " + resp.statusCode()); // sin el cuerpo: acaba en los logs de CI
        }
        return JsonParser.parseString(resp.body()).getAsJsonObject();
    }

    // ---------- formato ----------

    private static String euros(double v) {
        return String.format(new Locale("es", "ES"), "%,.2f €", v);
    }

    private static String fecha(String iso) {
        LocalDate d = LocalDate.parse(iso);
        return String.format("%02d/%02d/%d", d.getDayOfMonth(), d.getMonthValue(), d.getYear());
    }

    // ---------- Word ----------

    private static void generarWord(JsonObject d, String nombreMes, File salida) throws Exception {
        double total = d.get("total").getAsDouble();
        double anterior = d.get("total_anterior").getAsDouble();
        int compras = d.get("compras").getAsInt();
        double max = d.get("compra_max").getAsDouble();

        try (XWPFDocument doc = new XWPFDocument()) {
            titulo(doc, "Informe mensual · " + nombreMes, 22);
            parrafo(doc, "Nevera · resumen de gastos e inventario", 11, false, "666666");

            seccion(doc, "Gastos");
            XWPFTable t = doc.createTable(0, 0);
            fila(t, "Total gastado", euros(total), true);
            fila(t, "Compras registradas", String.valueOf(compras), false);
            fila(t, "Gasto medio por compra", compras > 0 ? euros(total / compras) : "—", false);
            fila(t, "Compra más cara", compras > 0 ? euros(max) : "—", false);
            fila(t, "Mes anterior", euros(anterior), false);
            fila(t, "Variación", variacion(total, anterior), false);

            JsonArray gastos = d.getAsJsonArray("gastos");
            if (gastos.size() > 0) {
                seccion(doc, "Detalle de compras");
                XWPFTable td = doc.createTable(0, 0);
                fila(td, "Fecha", "Importe", true);
                for (JsonElement e : gastos) {
                    JsonObject g = e.getAsJsonObject();
                    fila(td, fecha(g.get("fecha").getAsString()), euros(g.get("total").getAsDouble()), false);
                }
            } else {
                parrafo(doc, "No hay compras registradas este mes.", 11, false, "666666");
            }

            seccion(doc, "Productos del mes");
            if (d.has("productos_n") && d.get("productos_n").getAsInt() > 0) {
                ranking(doc, "Más comprados", d.getAsJsonArray("mas_comprados"), "Unidades", false);
                ranking(doc, "Menos comprados", d.getAsJsonArray("menos_comprados"), "Unidades", false);
                ranking(doc, "Más caros (precio por unidad)", d.getAsJsonArray("mas_caros"), "Precio", true);
                ranking(doc, "Más baratos (precio por unidad)", d.getAsJsonArray("mas_baratos"), "Precio", true);
            } else {
                parrafo(doc, "Aún no hay líneas de ticket guardadas este mes.", 11, false, "666666");
            }

            seccion(doc, "Inventario");
            parrafo(doc, "Productos añadidos en el mes: " + d.get("anadidos").getAsInt(), 11, false, "000000");
            parrafo(doc, "Productos actualmente en la nevera: " + d.get("en_inventario").getAsInt(), 11, false, "000000");
            JsonArray cats = d.getAsJsonArray("por_categoria");
            if (cats.size() > 0) {
                XWPFTable tc = doc.createTable(0, 0);
                fila(tc, "Categoría", "Productos añadidos", true);
                for (JsonElement e : cats) {
                    JsonObject c = e.getAsJsonObject();
                    fila(tc, c.get("categoria").getAsString(), String.valueOf(c.get("n").getAsInt()), false);
                }
            }

            JsonArray cad = d.getAsJsonArray("caducan_pronto");
            if (cad.size() > 0) {
                seccion(doc, "Caducan en los próximos 7 días");
                XWPFTable tk = doc.createTable(0, 0);
                fila(tk, "Producto", "Caduca", true);
                for (JsonElement e : cad) {
                    JsonObject c = e.getAsJsonObject();
                    fila(tk, c.get("nombre").getAsString(), fecha(c.get("fecha").getAsString()), false);
                }
            }

            try (FileOutputStream out = new FileOutputStream(salida)) {
                doc.write(out);
            }
        }
    }

    private static void ranking(XWPFDocument doc, String titulo, JsonArray filas, String cabecera, boolean precio) {
        if (filas == null || filas.size() == 0) return;
        parrafo(doc, titulo, 12, true, "000000");
        XWPFTable t = doc.createTable(0, 0);
        fila(t, "Producto", cabecera, true);
        for (JsonElement e : filas) {
            JsonObject p = e.getAsJsonObject();
            String valor = precio
                    ? euros(p.get("precio_unidad").getAsDouble())
                    : String.valueOf(p.get("unidades").getAsInt());
            fila(t, p.get("nombre").getAsString(), valor, false);
        }
    }

    private static String variacion(double actual, double anterior) {
        if (anterior <= 0) return "—";
        double pct = (actual - anterior) / anterior * 100.0;
        return String.format(new Locale("es", "ES"), "%+.1f %%", pct);
    }

    private static void titulo(XWPFDocument doc, String texto, int tam) {
        XWPFParagraph p = doc.createParagraph();
        p.setAlignment(ParagraphAlignment.LEFT);
        XWPFRun r = p.createRun();
        r.setText(texto);
        r.setBold(true);
        r.setFontSize(tam);
        r.setColor("1B5E20");
    }

    private static void seccion(XWPFDocument doc, String texto) {
        XWPFParagraph p = doc.createParagraph();
        p.setSpacingBefore(300);
        XWPFRun r = p.createRun();
        r.setText(texto);
        r.setBold(true);
        r.setFontSize(14);
        r.setColor("1B5E20");
    }

    private static void parrafo(XWPFDocument doc, String texto, int tam, boolean negrita, String color) {
        XWPFParagraph p = doc.createParagraph();
        XWPFRun r = p.createRun();
        r.setText(texto);
        r.setBold(negrita);
        r.setFontSize(tam);
        r.setColor(color);
    }

    private static void fila(XWPFTable t, String a, String b, boolean negrita) {
        // POI crea la tabla con una fila vacia: la reutilizamos para la primera fila
        boolean vacia = t.getNumberOfRows() == 1 && t.getRow(0).getCell(0).getText().isEmpty();
        XWPFTableRow row = vacia ? t.getRow(0) : t.createRow();
        while (row.getTableCells().size() < 2) row.addNewTableCell();
        celda(row, 0, a, negrita);
        celda(row, 1, b, negrita);
    }

    private static void celda(XWPFTableRow row, int i, String texto, boolean negrita) {
        var c = row.getCell(i);
        c.removeParagraph(0);
        XWPFParagraph p = c.addParagraph();
        XWPFRun r = p.createRun();
        r.setText(texto);
        r.setBold(negrita);
        r.setFontSize(11);
    }

    // ---------- correo ----------

    private static void enviarCorreo(File docx, String nombreMes, JsonObject d) throws Exception {
        String usuario = env("SMTP_USER");
        String clave = env("SMTP_PASS");
        String destino = env("DESTINO");

        Properties props = new Properties();
        props.put("mail.smtp.host", "smtp.gmail.com");
        props.put("mail.smtp.port", "587");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.starttls.required", "true");        // nunca enviar la contraseña en claro
        props.put("mail.smtp.ssl.checkserveridentity", "true");
        Session sesion = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(usuario, clave);
            }
        });

        double total = d.get("total").getAsDouble();
        int compras = d.get("compras").getAsInt();
        String cuerpo = "Informe de " + nombreMes + "\n\n"
                + "Total gastado: " + euros(total) + "\n"
                + "Compras: " + compras + "\n"
                + "Variación vs mes anterior: " + variacion(total, d.get("total_anterior").getAsDouble()) + "\n\n"
                + "Encontrarás el detalle en el Word adjunto.";

        MimeMessage msg = new MimeMessage(sesion);
        msg.setFrom(new InternetAddress(usuario, "Nevera"));
        msg.setRecipients(Message.RecipientType.TO, InternetAddress.parse(destino));
        msg.setSubject("Informe mensual · " + nombreMes, "UTF-8");

        MimeBodyPart texto = new MimeBodyPart();
        texto.setText(cuerpo, "UTF-8");
        MimeBodyPart adjunto = new MimeBodyPart();
        adjunto.setDataHandler(new DataHandler(new FileDataSource(docx)));
        adjunto.setFileName(docx.getName());
        MimeMultipart partes = new MimeMultipart();
        partes.addBodyPart(texto);
        partes.addBodyPart(adjunto);
        msg.setContent(partes);
        Transport.send(msg);
    }
}
