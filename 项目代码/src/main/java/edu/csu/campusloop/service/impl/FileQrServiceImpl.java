package edu.csu.campusloop.service.impl;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.qrcode.QRCodeWriter;
import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.FileTokens;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.mapper.ExchangeOrderMapper;
import edu.csu.campusloop.mapper.SwapGroupMapper;
import edu.csu.campusloop.service.FileQrService;
import edu.csu.campusloop.service.FileStorageService.Download;
import edu.csu.campusloop.util.JsonUtil;
import edu.csu.campusloop.util.TimeUtil;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Map;
import javax.imageio.ImageIO;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

@Service
public class FileQrServiceImpl implements FileQrService {
    private final ExchangeOrderMapper orders;
    private final SwapGroupMapper swaps;
    private final OwnershipGuard ownership;
    private final FileTokens tokens;
    private final JsonUtil json;

    public FileQrServiceImpl(ExchangeOrderMapper orders, SwapGroupMapper swaps, OwnershipGuard ownership,
                             FileTokens tokens, JsonUtil json) {
        this.orders = orders;
        this.swaps = swaps;
        this.ownership = ownership;
        this.tokens = tokens;
        this.json = json;
    }

    @Override
    public Download order(Integer id) {
        var order = orders.findById(id);
        BizException.isTrue(order != null, ResultCode.NOT_FOUND);
        ownership.requireParticipant(order.fromUserId, order.toUserId);
        BizException.isTrue(order.orderStatus == Statuses.Order.HANDOVER.code(), ResultCode.INVALID_STATE);
        return render("order", "orderId", id, order.verifyTokenHash, order.verifyExpiresAt);
    }

    @Override
    public Download swap(Integer id) {
        var group = swaps.findById(id);
        BizException.isTrue(group != null, ResultCode.NOT_FOUND);
        ownership.requireSwapMember(id);
        BizException.isTrue(group.status == Statuses.Swap.HANDOVER.code(), ResultCode.INVALID_STATE);
        return render("swap", "groupId", id, group.verifyTokenHash, group.verifyExpiresAt);
    }

    private Download render(String kind, String field, Integer id, String digest, LocalDateTime expires) {
        BizException.isTrue(digest != null && expires != null && expires.isAfter(TimeUtil.now()), ResultCode.INVALID_STATE);
        String token = tokens.handover(kind, id, digest, expires);
        String payload = json.toJson(Map.of(field, id, "verifyCode", token));
        return new Download(new ByteArrayResource(png(payload)), kind + "-" + id + ".png", MediaType.IMAGE_PNG, true);
    }

    static byte[] png(String payload) {
        try (var output = new ByteArrayOutputStream()) {
            var matrix = new QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 256, 256);
            var image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_BYTE_BINARY);
            for (int y = 0; y < matrix.getHeight(); y++) {
                for (int x = 0; x < matrix.getWidth(); x++) {
                    image.setRGB(x, y, matrix.get(x, y) ? 0xff000000 : 0xffffffff);
                }
            }
            if (ImageIO.write(image, "png", output)) {
                return output.toByteArray();
            }
        } catch (WriterException | IOException unavailable) {
            throw new BizException(ResultCode.FILE_GEN_FAIL);
        }
        throw new BizException(ResultCode.FILE_GEN_FAIL);
    }
}
