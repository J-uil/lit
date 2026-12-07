package com.campus.order.service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 生成 Word（.docx）报告。
 *
 * 不依赖 Apache POI：.docx 本质是一个 zip + 若干 OOXML 部分，
 * 这里直接拼最小可用的 WordprocessingML，Word / WPS / Pages 都能打开，
 * 文件小、启动快、离线环境也不需要额外下载依赖。
 *
 * 注意：这是有状态的构建器（每次导出 new 一个），不要注册成单例 Bean。
 */
public class DocxService {

    private static final String FONT = "微软雅黑";

    private final StringBuilder body = new StringBuilder();

    /* ==================== 对外内容 API ==================== */

    /** 文档大标题 */
    public DocxService title(String text, String subtitle) {
        body.append(paragraph(text, 20, true, "1F3A63", 0, 120));
        if (subtitle != null) {
            body.append(paragraph(subtitle, 10, false, "7A8699", 0, 240));
        }
        return this;
    }

    /** 一级标题 */
    public DocxService h1(String text) {
        body.append(paragraph(text, 14, true, "1F3A63", 260, 100));
        return this;
    }

    /** 普通段落 */
    public DocxService text(String text) {
        body.append(paragraph(text, 10.5, false, "333333", 0, 80));
        return this;
    }

    /** 两列信息表（字段 / 值） */
    public DocxService kvTable(List<String[]> pairs) {
        body.append(table(new String[]{"项目", "内容"}, pairs, new int[]{3200, 12000}));
        return this;
    }

    /** 数据表 */
    public DocxService table(String[] head, List<String[]> rows, int[] widths) {
        body.append(buildTable(head, rows, widths));
        return this;
    }

    /** 输出 docx 字节 */
    public byte[] toBytes() {
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(bos, StandardCharsets.UTF_8)) {

            put(zip, "[Content_Types].xml", contentTypes());
            put(zip, "_rels/.rels", rootRels());
            put(zip, "word/_rels/document.xml.rels", documentRels());
            put(zip, "word/styles.xml", styles());
            put(zip, "word/document.xml", document());
            zip.finish();
            return bos.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("生成 Word 文档失败：" + e.getMessage(), e);
        }
    }

    /* ==================== OOXML 拼装 ==================== */

    private void put(ZipOutputStream zip, String name, String content) throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private String document() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
                + "<w:body>" + body
                // A4 横向，页边距 0.5 英寸，方便放多列表格
                + "<w:sectPr>"
                + "<w:pgSz w:w=\"16838\" w:h=\"11906\" w:orient=\"landscape\"/>"
                + "<w:pgMar w:top=\"720\" w:right=\"720\" w:bottom=\"720\" w:left=\"720\" "
                + "w:header=\"425\" w:footer=\"425\" w:gutter=\"0\"/>"
                + "</w:sectPr>"
                + "</w:body></w:document>";
    }

    private String paragraph(String text, double sizePt, boolean bold, String color,
                             int spaceBefore, int spaceAfter) {
        int sz = (int) Math.round(sizePt * 2); // Word 用半磅
        return "<w:p><w:pPr>"
                + "<w:spacing w:before=\"" + spaceBefore + "\" w:after=\"" + spaceAfter + "\"/>"
                + "</w:pPr>"
                + "<w:r><w:rPr>"
                + "<w:rFonts w:ascii=\"" + FONT + "\" w:hAnsi=\"" + FONT + "\" w:eastAsia=\"" + FONT + "\"/>"
                + (bold ? "<w:b/>" : "")
                + "<w:color w:val=\"" + color + "\"/>"
                + "<w:sz w:val=\"" + sz + "\"/><w:szCs w:val=\"" + sz + "\"/>"
                + "</w:rPr><w:t xml:space=\"preserve\">" + esc(text) + "</w:t></w:r></w:p>";
    }

    private String buildTable(String[] head, List<String[]> rows, int[] widths) {
        StringBuilder sb = new StringBuilder();
        sb.append("<w:tbl><w:tblPr>")
                .append("<w:tblW w:w=\"0\" w:type=\"auto\"/>")
                .append("<w:tblBorders>")
                .append(border("top")).append(border("left")).append(border("bottom"))
                .append(border("right")).append(border("insideH")).append(border("insideV"))
                .append("</w:tblBorders>")
                .append("<w:tblLayout w:type=\"fixed\"/>")
                .append("</w:tblPr><w:tblGrid>");
        for (int w : widths) {
            sb.append("<w:gridCol w:w=\"").append(w).append("\"/>");
        }
        sb.append("</w:tblGrid>");

        // 表头
        sb.append("<w:tr><w:trPr><w:tblHeader/></w:trPr>");
        for (int i = 0; i < head.length; i++) {
            sb.append(cell(head[i], widths[i], true));
        }
        sb.append("</w:tr>");

        // 数据行
        for (String[] row : rows) {
            sb.append("<w:tr>");
            for (int i = 0; i < widths.length; i++) {
                String v = i < row.length ? row[i] : "";
                sb.append(cell(v, widths[i], false));
            }
            sb.append("</w:tr>");
        }
        sb.append("</w:tbl>");
        // 表格后留一点空
        sb.append(paragraph("", 6, false, "FFFFFF", 0, 60));
        return sb.toString();
    }

    private String border(String side) {
        return "<w:" + side + " w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"C9D3E0\"/>";
    }

    private String cell(String text, int width, boolean headCell) {
        int sz = headCell ? 18 : 17;
        return "<w:tc><w:tcPr><w:tcW w:w=\"" + width + "\" w:type=\"dxa\"/>"
                + "<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"" + (headCell ? "EAF1FB" : "FFFFFF") + "\"/>"
                + "<w:vAlign w:val=\"center\"/></w:tcPr>"
                + "<w:p><w:pPr><w:spacing w:before=\"20\" w:after=\"20\"/></w:pPr>"
                + "<w:r><w:rPr>"
                + "<w:rFonts w:ascii=\"" + FONT + "\" w:hAnsi=\"" + FONT + "\" w:eastAsia=\"" + FONT + "\"/>"
                + (headCell ? "<w:b/>" : "")
                + "<w:sz w:val=\"" + sz + "\"/><w:szCs w:val=\"" + sz + "\"/>"
                + "</w:rPr><w:t xml:space=\"preserve\">" + esc(text) + "</w:t></w:r></w:p></w:tc>";
    }

    private String contentTypes() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                + "<Override PartName=\"/word/document.xml\" "
                + "ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>"
                + "<Override PartName=\"/word/styles.xml\" "
                + "ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml\"/>"
                + "</Types>";
    }

    private String rootRels() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" "
                + "Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" "
                + "Target=\"word/document.xml\"/>"
                + "</Relationships>";
    }

    private String documentRels() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" "
                + "Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" "
                + "Target=\"styles.xml\"/>"
                + "</Relationships>";
    }

    private String styles() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<w:styles xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
                + "<w:docDefaults><w:rPrDefault><w:rPr>"
                + "<w:rFonts w:ascii=\"" + FONT + "\" w:hAnsi=\"" + FONT + "\" w:eastAsia=\"" + FONT + "\"/>"
                + "<w:sz w:val=\"21\"/><w:szCs w:val=\"21\"/>"
                + "</w:rPr></w:rPrDefault>"
                + "<w:pPrDefault><w:pPr><w:spacing w:after=\"80\"/></w:pPr></w:pPrDefault>"
                + "</w:docDefaults>"
                + "<w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\">"
                + "<w:name w:val=\"Normal\"/></w:style>"
                + "</w:styles>";
    }

    /** XML 转义，避免标题里的 & < > 破坏文档 */
    private String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;")
                .replace("\r", " ").replace("\n", " ");
    }
}
