package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.FileTokens;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.entity.Donation;
import edu.csu.campusloop.mapper.ClubMapper;
import edu.csu.campusloop.mapper.DonationMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.service.FileStorageService;
import edu.csu.campusloop.service.FileStorageService.FileKind;
import edu.csu.campusloop.util.TimeUtil;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class CertificateFileGenerator {
    private final DonationMapper donations;
    private final ItemMapper items;
    private final ClubMapper clubs;
    private final FileStorageService storage;
    private final FileTokens tokens;
    private final String fontFile;

    public CertificateFileGenerator(DonationMapper donations, ItemMapper items, ClubMapper clubs,
                                    FileStorageService storage, FileTokens tokens,
                                    @Value("${campus-loop.storage.pdf-font:}") String fontFile) {
        this.donations = donations;
        this.items = items;
        this.clubs = clubs;
        this.storage = storage;
        this.tokens = tokens;
        this.fontFile = fontFile;
    }

    public void generate(Integer id) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Donation certificate generation requires committed receipt data");
        }
        var donation = donations.findById(id);
        if (donation == null || donation.status != Statuses.Donation.RECEIVED.code() ||
                (donation.certificateStatus != Statuses.Certificate.PENDING.code() &&
                        donation.certificateStatus != Statuses.Certificate.FAILED.code())) {
            return;
        }
        FileStorageService.StoredFile file = null;
        boolean saved = false;
        try {
            var itemLabel = items.historicalTitle(donation.itemId);
            var clubLabel = clubs.historicalName(donation.clubId);
            BizException.isTrue(donation.receivedAt != null && donation.certificateNo != null && !fontFile.isBlank() && itemLabel != null && clubLabel != null,
                    ResultCode.FILE_GEN_FAIL);
            String code = tokens.certificate(id, donation.certificateNo, donation.certificateTokenHash);
            file = storage.storeGenerated(output -> render(output, donation, itemLabel, clubLabel, code), FileKind.CERTIFICATE);
            saved = donations.markCertificateReady(id, donation.certificateNo, donation.certificateTokenHash,
                    file.relativePath()) == 1;
        } catch (RuntimeException unavailable) {
            donations.markCertificateFailed(id);
            throw new BizException(ResultCode.FILE_GEN_FAIL);
        } finally {
            if (file != null && !saved) {
                storage.deleteQuietly(file.relativePath());
            }
        }
    }

    private void render(OutputStream out, Donation donation, String item, String club, String code) throws IOException {
        try (var doc = new PDDocument(); var fontSource = Files.newInputStream(Path.of(fontFile))) {
            var page = new PDPage();
            doc.addPage(page);
            var font = PDType0Font.load(doc, fontSource, true);
            String[] lines = {"校园闲置互助流转平台", "公益捐赠入库凭证", "凭证编号  " + donation.certificateNo,
                    "物品  " + item, "接收社团  " + club, "实际入库时间  " + TimeUtil.format(donation.receivedAt)};
            try (var content = new PDPageContentStream(doc, page)) {
                float y = page.getMediaBox().getHeight() - 68;
                float width = page.getMediaBox().getWidth() - 108;
                content.beginText();
                content.newLineAtOffset(54, y);
                content.setLeading(25);
                for (int i = 0; i < lines.length; i++) {
                    int size = i < 2 ? 20 : 12;
                    content.setFont(font, size);
                    for (String part : wrap(clean(lines[i], font), font, size, width)) {
                        content.showText(part);
                        content.newLine();
                        y -= 25;
                    }
                }
                content.endText();
                float qrBottom = y - 139;
                content.drawImage(PDImageXObject.createFromByteArray(doc, FileQrServiceImpl.png(code), "verification"),
                        54, qrBottom, 130, 130);
                content.beginText();
                content.setFont(font, 9);
                content.setLeading(14);
                content.newLineAtOffset(54, qrBottom - 18);
                for (String part : wrap(clean("验真码  " + code, font), font, 9, width)) {
                    content.showText(part);
                    content.newLine();
                }
                content.endText();
            }
            doc.save(out);
        }
    }

    private static List<String> wrap(String text, PDType0Font font, int size, float maxWidth) throws IOException {
        var lines = new ArrayList<String>();
        var line = new StringBuilder();
        float width = 0;
        for (var it = text.codePoints().iterator(); it.hasNext(); ) {
            String character = new String(Character.toChars(it.nextInt()));
            float glyphWidth = font.getStringWidth(character) * size / 1000;
            if (width + glyphWidth > maxWidth && !line.isEmpty()) {
                lines.add(line.toString());
                line.setLength(0);
                width = 0;
            }
            line.append(character);
            width += glyphWidth;
        }
        lines.add(line.toString());
        return lines;
    }

    private static String clean(String text, PDType0Font font) throws IOException {
        var safe = new StringBuilder();
        for (var it = text.codePoints().iterator(); it.hasNext(); ) {
            int point = it.nextInt();
            String character = Character.isISOControl(point) ? " " : new String(Character.toChars(point));
            try {
                font.getStringWidth(character);
                safe.append(character);
            } catch (IllegalArgumentException unsupported) {
                safe.append('?');
            }
        }
        return safe.toString();
    }
}
