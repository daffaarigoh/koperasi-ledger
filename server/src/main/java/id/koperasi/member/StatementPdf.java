package id.koperasi.member;

import id.koperasi.member.MemberService.Statement;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.FontFactory;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;

/** A member's account statement on A4. */
final class StatementPdf {
    private static final Locale INDONESIA = Locale.of("id", "ID");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", INDONESIA);
    private static final Color GREEN = new Color(0x0B, 0x4F, 0x3F);
    private static final Color STRIPE = new Color(0xE6, 0xF3, 0xEA);
    private static final Font TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, GREEN);
    private static final Font HEAD = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
    private static final Font TEXT = FontFactory.getFont(FontFactory.HELVETICA, 9);
    private static final Font BOLD = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9);

    private StatementPdf() {}

    static byte[] render(Statement statement, LocalDate printedOn) {
        var out = new ByteArrayOutputStream();
        try (var document = new Document(PageSize.A4, 48, 48, 48, 48)) {
            PdfWriter.getInstance(document, out);
            document.addTitle("Rekening koran " + statement.member().number());
            document.open();
            document.add(new Paragraph("Rekening Koran", TITLE));
            document.add(new Paragraph("Koperasi Karyawan Sejahtera (data contoh)", TEXT));
            var details = new Paragraph("%s, %s\n%s\nPeriode %s sampai %s, dicetak %s".formatted(
                statement.member().name(), statement.member().number(), statement.member().department(),
                DAY.format(statement.from()), DAY.format(statement.to()), DAY.format(printedOn)), TEXT);
            details.setSpacingBefore(12);
            details.setSpacingAfter(12);
            document.add(details);

            var table = new PdfPTable(new float[] {15, 40, 15, 15, 15});
            table.setWidthPercentage(100);
            table.setHeaderRows(1);
            for (var title : new String[] {"Tanggal", "Keterangan", "Simpanan", "Pinjaman", "Saldo simpanan"}) {
                table.addCell(cell(title, HEAD, GREEN, title.equals("Tanggal") || title.equals("Keterangan")));
            }
            var balance = statement.opening();
            row(table, Color.WHITE, BOLD, "", "Saldo awal", "", "", money(balance));
            var striped = true;
            for (var item : statement.movements()) {
                balance += item.savings();
                row(table, striped ? STRIPE : Color.WHITE, TEXT, DAY.format(item.date()), item.description(),
                    item.savings() == 0 ? "" : money(item.savings()), item.loan() == 0 ? "" : money(item.loan()), money(balance));
                striped = !striped;
            }
            row(table, Color.WHITE, BOLD, "", "Saldo akhir", "", "", money(balance));
            document.add(table);
            var note = new Paragraph("Kolom Pinjaman: angka positif menambah sisa pinjaman, angka negatif menguranginya. Dalam rupiah.", TEXT);
            note.setSpacingBefore(10);
            document.add(note);
        }
        return out.toByteArray();
    }

    private static String money(long amount) {
        return NumberFormat.getIntegerInstance(INDONESIA).format(amount);
    }

    private static void row(PdfPTable table, Color color, Font font, String date, String text, String savings, String loan, String balance) {
        table.addCell(cell(date, font, color, true));
        table.addCell(cell(text, font, color, true));
        table.addCell(cell(savings, font, color, false));
        table.addCell(cell(loan, font, color, false));
        table.addCell(cell(balance, font, color, false));
    }

    private static PdfPCell cell(String text, Font font, Color color, boolean left) {
        var cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(left ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
        cell.setBackgroundColor(color);
        cell.setBorder(0);
        cell.setPadding(5);
        return cell;
    }
}
