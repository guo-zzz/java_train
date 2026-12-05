import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.decoder.Decoder;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.qrcode.encoder.Encoder;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotBlank;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class WarComponentSmoke {

    private static final String CAPTION = "校园闲置互助流转平台";

    public static void main(String[] args) throws Exception {
        verifyValidationAndAop();
        verifyRedis();
        verifyMailAndPassword();
        verifyPdf(Path.of(args[0]));
        verifyExcelAndQr();
    }

    private static void verifyValidationAndAop() {
        try (var validators = Validation.buildDefaultValidatorFactory()) {
            require(validators.getValidator().validate(new Label(" ")).size() == 1,
                    "Bean Validation did not reject a blank label");
        }
        System.out.println("Bean Validation: @NotBlank rejected a blank label");

        var advice = new PingAdvice();
        var factory = new AspectJProxyFactory(new PingTarget());
        factory.addAspect(advice);
        PingTarget proxy = factory.getProxy();
        require("pong".equals(proxy.ping()) && advice.called, "AspectJ advice was not invoked");
        System.out.println("Spring AOP: AspectJ @Before advice invoked through a proxy");
    }

    private static void verifyRedis() {
        String host = System.getenv().getOrDefault("REDIS_HOST", "127.0.0.1");
        int port = Integer.parseInt(System.getenv().getOrDefault("REDIS_PORT", "6379"));
        String password = System.getenv().getOrDefault("REDIS_PASSWORD", "");
        var uri = RedisURI.Builder.redis(host, port);
        if (!password.isEmpty()) {
            uri.withPassword(password.toCharArray());
        }
        var client = RedisClient.create(uri.build());
        try (var connection = client.connect()) {
            require("PONG".equals(connection.sync().ping()), "Redis PING failed");
            System.out.println("Lettuce: Redis PING returned PONG");
        } finally {
            client.shutdown();
        }
    }

    private static void verifyMailAndPassword() throws Exception {
        var mail = new JavaMailSenderImpl();
        var message = mail.createMimeMessage();
        message.setSubject(CAPTION, "UTF-8");
        message.setText(CAPTION, "UTF-8");
        message.saveChanges();
        require(CAPTION.equals(message.getSubject()) && CAPTION.equals(message.getContent()),
                "Jakarta Mail MIME round trip failed");
        String smtpProvider = mail.getSession().getProvider("smtp").getClassName();
        require(smtpProvider.startsWith("org.eclipse.angus."), "Angus SMTP provider was not loaded");
        System.out.println("Mail: UTF-8 MIME round trip and SMTP provider " + smtpProvider);

        var encoder = new BCryptPasswordEncoder();
        String hash = encoder.encode("verification-sample");
        require(encoder.matches("verification-sample", hash) && !encoder.matches("incorrect", hash),
                "BCrypt password check failed");
        System.out.println("BCrypt: correct password matched and incorrect password was rejected");
    }

    private static void verifyPdf(Path fontFile) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var pdf = new PDDocument(); var fontStream = Files.newInputStream(fontFile)) {
            var page = new PDPage();
            pdf.addPage(page);
            var font = PDType0Font.load(pdf, fontStream, true);
            try (var content = new PDPageContentStream(pdf, page)) {
                content.beginText();
                content.setFont(font, 16);
                content.newLineAtOffset(72, 700);
                content.showText(CAPTION);
                content.endText();
            }
            pdf.save(bytes);
        }

        try (var pdf = Loader.loadPDF(bytes.toByteArray())) {
            var resources = pdf.getPage(0).getResources();
            var font = resources.getFont(resources.getFontNames().iterator().next());
            require(font.isEmbedded() && CAPTION.equals(new PDFTextStripper().getText(pdf).strip()),
                    "PDF did not preserve the embedded Chinese caption");
            var image = new PDFRenderer(pdf).renderImageWithDPI(0, 72);
            int width = image.getWidth();
            int height = image.getHeight();
            int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
            require(Arrays.stream(pixels).anyMatch(pixel -> (pixel & 0xFFFFFF) != 0xFFFFFF),
                    "PDF page rendered blank");
            System.out.println("PDFBox: " + font.getName() + " embedded, CJK text matched and rendered");
        }
    }

    private static void verifyExcelAndQr() throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var workbook = new XSSFWorkbook()) {
            workbook.createSheet("验收").createRow(0).createCell(0).setCellValue(CAPTION);
            workbook.write(bytes);
        }
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes.toByteArray()))) {
            require(CAPTION.equals(workbook.getSheet("验收").getRow(0).getCell(0).getStringCellValue()),
                    "XLSX round trip failed");
            System.out.println("POI: XLSX round trip preserved the Chinese worksheet and cell value");
        }

        var modules = Encoder.encode("campus-loop", ErrorCorrectionLevel.M).getMatrix();
        var bits = new BitMatrix(modules.getWidth(), modules.getHeight());
        for (int y = 0; y < modules.getHeight(); y++) {
            for (int x = 0; x < modules.getWidth(); x++) {
                if (modules.get(x, y) == 1) {
                    bits.set(x, y);
                }
            }
        }
        require("campus-loop".equals(new Decoder().decode(bits).getText()), "QR round trip failed");
        System.out.println("ZXing: QR encoding and decoding round trip passed");
    }

    private static void require(boolean passed, String message) {
        if (!passed) {
            throw new IllegalStateException(message);
        }
    }

    record Label(@NotBlank String value) {}

    public static class PingTarget {
        public String ping() {
            return "pong";
        }
    }

    @Aspect
    public static class PingAdvice {
        boolean called;

        @Before("execution(* ping())")
        public void beforePing() {
            called = true;
        }
    }
}
