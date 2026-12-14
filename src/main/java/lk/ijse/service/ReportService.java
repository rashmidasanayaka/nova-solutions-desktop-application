package lk.ijse.service;

import lk.ijse.dao.ReportDao;
import lk.ijse.model.MasterRecord;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Loads report data and exports a JasperReports PDF. */
public class ReportService {
    private final ReportDao reportDao = new ReportDao();

    public List<MasterRecord> load(String kind, LocalDate from, LocalDate to) throws SQLException {
        if (kind == null || !Arrays.asList("SALES", "INVENTORY", "PURCHASES", "REPAIRS", "PAYMENTS").contains(kind))
            throw new IllegalArgumentException("Choose a report type.");
        if (!"INVENTORY".equals(kind) && (from == null || to == null || from.isAfter(to)))
            throw new IllegalArgumentException("Choose a valid date range.");
        return reportDao.load(kind, from, to);
    }

    public List<String> getColumns(String kind) {
        switch (kind) {
            case "SALES": return Arrays.asList("sale_number", "invoice", "customer", "sold_at", "units", "total");
            case "INVENTORY": return Arrays.asList("code", "product", "category", "in_stock", "reorder_at", "status");
            case "PURCHASES": return Arrays.asList("purchase_number", "supplier", "received_at", "item_lines", "units", "total_cost");
            case "REPAIRS": return Arrays.asList("ticket", "customer", "device", "technician", "status", "received_at");
            case "PAYMENTS": return Arrays.asList("reference", "transaction_ref", "customer", "amount", "method", "status", "payment_date");
            default: return new ArrayList<>();
        }
    }

    public List<String> getColumnLabels(String kind) {
        switch (kind) {
            case "SALES": return Arrays.asList("Sale #", "Invoice", "Customer", "Date", "Units", "Total (Rs.)");
            case "INVENTORY": return Arrays.asList("Code", "Product", "Category", "In stock", "Reorder at", "Status");
            case "PURCHASES": return Arrays.asList("Purchase #", "Supplier", "Received", "Lines", "Units", "Cost (Rs.)");
            case "REPAIRS": return Arrays.asList("Ticket", "Customer", "Device", "Technician", "Status", "Received");
            case "PAYMENTS": return Arrays.asList("Reference", "Transaction", "Customer", "Amount", "Method", "Status", "Date");
            default: return new ArrayList<>();
        }
    }

    public void exportPdf(String kind, LocalDate from, LocalDate to, List<MasterRecord> rows, Path output)
            throws Exception {
        List<String> columns = getColumns(kind);
        List<String> labels = getColumnLabels(kind);
        if (columns.isEmpty()) throw new IllegalArgumentException("Choose a report type.");
        List<Map<String, ?>> data = new ArrayList<>();
        for (MasterRecord row : rows) {
            Map<String, Object> values = new LinkedHashMap<>();
            for (int i = 0; i < columns.size(); i++) values.put("col" + i, row.getValue(columns.get(i)));
            data.add(values);
        }
        String title = kind.substring(0, 1) + kind.substring(1).toLowerCase() + " Report";
        String period = "INVENTORY".equals(kind) ? "Current stock levels"
                : from + " to " + to;
        JasperReport report = JasperCompileManager.compileReport(new ByteArrayInputStream(
                buildTemplate(title, period, labels).getBytes(StandardCharsets.UTF_8)));
        JRDataSource source = new JRMapCollectionDataSource(data);
        JasperPrint print = JasperFillManager.fillReport(report, new LinkedHashMap<>(), source);
        Path parent = output.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        JasperExportManager.exportReportToPdfFile(print, output.toString());
    }

    private String buildTemplate(String title, String period, List<String> labels) {
        int pageWidth = 842, margin = 20, columnWidth = pageWidth - margin * 2;
        int cellWidth = columnWidth / labels.size();
        StringBuilder xml = new StringBuilder();
        xml.append("<jasperReport xmlns=\"http://jasperreports.sourceforge.net/jasperreports\" ")
                .append("xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" ")
                .append("xsi:schemaLocation=\"http://jasperreports.sourceforge.net/jasperreports http://jasperreports.sourceforge.net/xsd/jasperreport.xsd\" ")
                .append("name=\"shopReport\" pageWidth=\"842\" pageHeight=\"595\" ")
                .append("columnWidth=\"").append(columnWidth).append("\" leftMargin=\"20\" rightMargin=\"20\" topMargin=\"20\" bottomMargin=\"20\">");
        for (int i = 0; i < labels.size(); i++) xml.append("<field name=\"col").append(i).append("\" class=\"java.lang.String\"/>");
        xml.append("<title><band height=\"56\"><staticText><reportElement x=\"0\" y=\"0\" width=\"")
                .append(columnWidth).append("\" height=\"28\"/><textElement><font size=\"18\" isBold=\"true\"/></textElement><text><![CDATA[")
                .append(title).append("]]></text></staticText><staticText><reportElement x=\"0\" y=\"30\" width=\"")
                .append(columnWidth).append("\" height=\"20\"/><text><![CDATA[").append(period)
                .append("]]></text></staticText></band></title><columnHeader><band height=\"28\">");
        for (int i = 0; i < labels.size(); i++) {
            xml.append("<staticText><reportElement x=\"").append(i * cellWidth).append("\" y=\"0\" width=\"")
                    .append(i == labels.size() - 1 ? columnWidth - i * cellWidth : cellWidth)
                    .append("\" height=\"28\"/><box><pen lineWidth=\"0.5\"/></box><textElement><font isBold=\"true\"/></textElement><text><![CDATA[")
                    .append(labels.get(i)).append("]]></text></staticText>");
        }
        xml.append("</band></columnHeader><detail><band height=\"24\">");
        for (int i = 0; i < labels.size(); i++) {
            xml.append("<textField isStretchWithOverflow=\"true\"><reportElement x=\"").append(i * cellWidth)
                    .append("\" y=\"0\" width=\"").append(i == labels.size() - 1 ? columnWidth - i * cellWidth : cellWidth)
                    .append("\" height=\"24\"/><box><pen lineWidth=\"0.25\"/></box><textFieldExpression><![CDATA[$F{col")
                    .append(i).append("}]]></textFieldExpression></textField>");
        }
        xml.append("</band></detail></jasperReport>");
        return xml.toString();
    }
}
