package edu.csu.campusloop.common;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class ImageValidator {
    public static final int MAX_BYTES = 2 * 1024 * 1024;
    private static final Map<String, String> FORMATS = Map.of("jpg", "jpeg", "jpeg", "jpeg", "png", "png", "webp", "webp");

    public void validateCount(int retained, int added) {
        long total = retained + (long) added;
        BizException.isTrue(retained >= 0 && added >= 0 && total >= 1 && total <= 5, ResultCode.INVALID_IMAGE);
    }

    public String validate(MultipartFile file) {
        String extension = validateMetadata(file);
        try (var stream = file.getInputStream()) {
            decode(stream, extension);
        } catch (IOException unreadable) {
            throw new BizException(ResultCode.INVALID_IMAGE);
        }
        return extension;
    }

    public String validateMetadata(MultipartFile file) {
        BizException.isTrue(file != null && !file.isEmpty() && file.getSize() <= MAX_BYTES, ResultCode.INVALID_IMAGE);
        String filename = file.getOriginalFilename();
        BizException.isTrue(filename == null || (filename.indexOf('/') < 0 && filename.indexOf('\\') < 0),
                ResultCode.PARAM_ERROR);
        int dot = filename == null ? -1 : filename.lastIndexOf('.');
        String format = dot < 0 ? null : FORMATS.get(filename.substring(dot + 1).toLowerCase(Locale.ROOT));
        BizException.isTrue(format != null && ("image/" + format).equalsIgnoreCase(file.getContentType()),
                ResultCode.INVALID_IMAGE);
        return format.equals("jpeg") ? "jpg" : format;
    }

    public void validateStaged(Path path, String extension) {
        try (var stream = Files.newInputStream(path)) {
            decode(stream, extension);
        } catch (IOException unreadable) {
            throw new BizException(ResultCode.INVALID_IMAGE);
        }
    }

    private void decode(InputStream input, String extension) {
        try (var image = new MemoryCacheImageInputStream(input)) {
            var readers = ImageIO.getImageReaders(image);
            BizException.isTrue(readers.hasNext(), ResultCode.INVALID_IMAGE);
            var reader = readers.next();
            try {
                reader.setInput(image, true, true);
                BizException.isTrue(reader.getFormatName().equalsIgnoreCase(FORMATS.get(extension)), ResultCode.INVALID_IMAGE);
                var params = reader.getDefaultReadParam();
                int step = Math.max(1, Math.max(reader.getWidth(0), reader.getHeight(0)) / 1024);
                params.setSourceSubsampling(step, step, 0, 0);
                BizException.isTrue(reader.read(0, params) != null, ResultCode.INVALID_IMAGE);
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException unreadable) {
            throw new BizException(ResultCode.INVALID_IMAGE);
        }
    }
}
