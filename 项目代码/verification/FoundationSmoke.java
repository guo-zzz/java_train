import edu.csu.campusloop.CampusLoopApplication;
import edu.csu.campusloop.common.*;
import edu.csu.campusloop.config.ScheduledJobs;
import edu.csu.campusloop.controller.NotificationController;
import edu.csu.campusloop.controller.TemplateController;
import edu.csu.campusloop.dto.NotifyIdDto;
import edu.csu.campusloop.dto.TemplateIdDto;
import edu.csu.campusloop.query.NotifyQuery;
import edu.csu.campusloop.service.FileStorageService;
import edu.csu.campusloop.service.NotificationService;
import edu.csu.campusloop.service.TemplateService;
import edu.csu.campusloop.service.impl.ItemStateService;
import edu.csu.campusloop.service.impl.NotificationServiceImpl;
import edu.csu.campusloop.service.impl.TemplateServiceImpl;
import edu.csu.campusloop.util.HashUtil;
import edu.csu.campusloop.util.TimeUtil;
import java.io.ByteArrayInputStream;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import javax.sql.DataSource;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class FoundationSmoke {
    static ObjectMapper json;
    static JdbcTemplate db;

    public static void main(String[] args) throws Exception {
        String url = System.getenv("CAMPUS_QA_JDBC_URL");
        String username = System.getenv("CAMPUS_QA_DB_USER");
        String password = System.getenv("CAMPUS_QA_DB_PASSWORD");
        require(url != null && url.matches("jdbc:mysql://127\\.0\\.0\\.1:\\d+/campus_loop_qa_[0-9a-f]+\\?.+"),
                "use a scratch schema named campus_loop_qa_<hex>");
        String scope;
        try (var con = DriverManager.getConnection(url, username, password);
             var command = con.createStatement();
             var row = command.executeQuery("SELECT accept_scope FROM club WHERE id=1")) {
            require(row.next(), "seeded first club");
            scope = HashUtil.sha256(row.getString(1));
        }
        Path directory = Path.of(System.getenv("CAMPUS_QA_STORAGE"));
        var signingKey = java.util.Base64.getEncoder().encodeToString(new java.security.SecureRandom().generateSeed(32));
        String pdfFont = System.getenv("CAMPUS_QA_PDF_FONT");
        require(pdfFont != null && java.nio.file.Files.isRegularFile(Path.of(pdfFont)), "set CAMPUS_QA_PDF_FONT");
        try (var app = new SpringApplicationBuilder(CampusLoopApplication.class).run(
                "--spring.profiles.active=test", "--spring.datasource.url=" + url,
                "--spring.datasource.username=" + username, "--spring.datasource.password=" + password,
                "--spring.data.redis.port=1", "--spring.data.redis.connect-timeout=200ms",
                "--campus-loop.storage.upload=" + directory.resolve("upload"),
                "--campus-loop.storage.certificate=" + directory.resolve("certificate"),
                "--campus-loop.storage.backup=" + directory.resolve("backup"),
                "--campus-loop.storage.signing-key=" + signingKey, "--campus-loop.storage.pdf-font=" + pdfFont,
                "--campus-loop.jobs.enabled=true", "--campus-loop.jobs.notify-cron=-", "--campus-loop.jobs.certificate-cron=-",
                "--campus-loop.jobs.order-cron=-", "--campus-loop.jobs.demand-cron=-", "--campus-loop.jobs.departure-cron=-",
                "--campus-loop.jobs.stats-cron=-", "--campus-loop.jobs.idempotency-cron=-",
                "--campus-loop.jobs.departure-scopes[1].scope-sha256=" + scope,
                "--campus-loop.jobs.departure-scopes[1].category-ids=11")) {
            json = app.getBean(ObjectMapper.class);
            db = new JdbcTemplate(app.getBean(DataSource.class));
            int port = Integer.parseInt(app.getEnvironment().getRequiredProperty("local.server.port"));
            var alice = new Browser(port);
            var bob = new Browser(port);
            var passwordEncoder = app.getBean(BCryptPasswordEncoder.class);
            String plaintext = UUID.randomUUID().toString().substring(0, 16);
            String digest = passwordEncoder.encode(plaintext);
            int user = user("qa_alice", digest);
            int other = user("qa_bob", digest);
            checkSignatures();
            alice.json("/api/health", null, null, 0);
            alice.json("/api/notify/list", null, null, 1002);
            alice.json("/api/login", "{}", null, 1003);
            alice.refreshToken();
            alice.json("/api/login", "{}", null, 1001);
            String old = alice.token;
            alice.login("qa_alice", plaintext);
            require(!old.equals(alice.token), "CSRF rotation");
            bob.refreshToken();
            bob.login("qa_bob", plaintext);

            int template = scalar("SELECT MIN(id) FROM item_template");
            var detail = alice.json("/api/template/detail?templateId=" + template, null, null, 0);
            require(detail.get("templateId").intValue() == template && !detail.has("passwordHash"), "detail projection");
            require(detail.get("checkedAt").stringValue().matches("[0-9-]+ [0-9:]+"), "standard timestamp");
            alice.json("/api/template/detail?templateId=0", null, null, 1001);
            var page = alice.json("/api/template/list?page=-2", null, null, 0);
            require(page.get("page").intValue() == 1 && page.get("pageSize").intValue() == 12 &&
                    page.get("total").longValue() == 2 && page.get("list").size() == 2, "page normalization");
            page = alice.json("/api/template/list?page=10&pageSize=101", null, null, 0);
            require(page.get("pageSize").intValue() == 100 && page.get("list").isEmpty(), "out-of-range page");

            var transaction = new TransactionTemplate(app.getBean(PlatformTransactionManager.class));
            var outbox = app.getBean(NotifyOutboxService.class);
            var payload = new NotifyOutboxService.Payload("QA notice", "QA notification");
            transaction.executeWithoutResult(status -> {
                require(outbox.enqueue("qa-notify", user, "system", "qa", 1, payload), "outbox insert");
                require(!outbox.enqueue("qa-notify", user, "system", "qa", 1, payload), "outbox duplicate");
                require(scalar("SELECT COUNT(*) FROM notify") == 0, "business transaction has no delivery");
            });
            var jobs = app.getBean(ScheduledJobs.class);
            jobs.notifyDispatch();
            jobs.notifyDispatch();
            require(scalar("SELECT COUNT(*) FROM notify WHERE event_key='qa-notify'") == 1, "delivery exactly once");
            int notify = scalar("SELECT id FROM notify WHERE event_key='qa-notify'");
            String read = "{\"notifyId\":" + notify + "}";
            bob.json("/api/notify/read", read, "foreign-owner", 1003);
            require(scalar("SELECT status FROM idempotency_record WHERE request_key='foreign-owner'") == 2, "failure recorded");
            bob.json("/api/notify/read", read, "foreign-owner", 2028);
            alice.json("/api/notify/read", read, null, 1001);
            alice.token = old;
            alice.json("/api/notify/read", read, "wrong-csrf", 1003);
            alice.refreshToken();
            alice.json("/api/notify/read", read, "notify-read", 0);
            require(alice.json("/api/notify/read", read, "notify-read", 0).booleanValue(), "same-key replay");
            alice.json("/api/notify/read", "{\"notifyId\":" + (notify + 1) + "}", "notify-read", 2028);
            require(alice.json("/api/notify/list", null, null, 0).get("list").get(0).get("isRead").booleanValue(),
                    "write committed and returned as VO");
            db.update("""
                INSERT INTO idempotency_record(user_id,api_key,request_key,request_hash,expires_at)
                VALUES (?,'API-037','qa-in-flight',SHA2('fixture',256),DATE_ADD(NOW(),INTERVAL 1 DAY))
                """, user);
            alice.json("/api/notify/read", read, "qa-in-flight", 2028);
            require(app.getBean(CacheService.class).getJson("qa:unavailable", String.class) == null, "Redis fallback");
            require(app.getBean(CacheService.class).incrWithTtl("qa:rate", Duration.ofMinutes(1)) == -1, "Redis rate fallback");

            String credential = UUID.randomUUID().toString();
            int order = order("qa-verify", item("qa-verify-item", other), user, other, 2, credential, false);
            String verify = json.writeValueAsString(java.util.Map.of("orderId", order, "verifyCode", credential));
            db.execute("CREATE TRIGGER qa_fail_audit BEFORE INSERT ON oper_log FOR EACH ROW SIGNAL SQLSTATE '45000'");
            try {
                alice.json("/api/order/verify", verify, "audit-fail", 3001);
                require(scalar("SELECT from_verified_at IS NULL FROM exchange_order WHERE id=" + order) == 1,
                        "critical audit rolled back the signoff");
                require(scalar("SELECT COUNT(*) FROM idempotency_record WHERE api_key='API-034:verified'") == 0,
                        "critical audit rolled back the archive");
            } finally {
                db.execute("DROP TRIGGER qa_fail_audit");
            }
            var first = alice.json("/api/order/verify", verify, "first-verify", 0);
            require(first.get("orderStatus").intValue() == 2 && !first.get("allVerified").booleanValue(), "first snapshot");
            var second = bob.json("/api/order/verify", verify, "second-verify", 0);
            require(second.get("orderStatus").intValue() == 3 && second.get("allVerified").booleanValue(), "final signoff");
            require(alice.json("/api/order/verify", verify, "new-request-key", 0).equals(first),
                    "original signoff replay across distinct keys");
            alice.json("/api/order/verify", verify.replace(credential, "bad-credential"), "wrong-token", 2011);
            require(scalar("SELECT COUNT(*) FROM credit_log WHERE biz_id=" + order) == 2, "two credit events");
            require(scalar("SELECT credit_score FROM user WHERE id=" + user) == 105, "authoritative credit balance");
            require(scalar("SELECT COUNT(*) FROM oper_log WHERE operation='order.verify' AND biz_id=" + order) >= 2,
                    "critical audit persisted");
            db.update("UPDATE idempotency_record SET expires_at=DATE_SUB(NOW(), INTERVAL 1 DAY)");
            jobs.cleanupIdempotency();
            require(scalar("SELECT COUNT(*) FROM idempotency_record") == 2, "only order archives survive expiry");
            require(alice.json("/api/order/verify", verify, "key-after-expiry", 0).equals(first), "archive after cleanup");

            int donated = item("qa-certificate-item", user);
            db.update("""
                INSERT INTO donation(item_id,donor_id,club_id,active_item_id,status,certificate_status,certificate_no,certificate_path)
                VALUES (?,?,1,?,2,2,'QA-CERT','certificate/qa/missing.pdf')
                """, donated, user, donated);
            int donation = scalar("SELECT id FROM donation WHERE certificate_no='QA-CERT'");
            String certificate = "/api/donation/certificate/" + donation;
            bob.reply(certificate, null, null, "application/pdf").expect(1003);
            alice.reply(certificate, null, null, "application/pdf").expect(3003);
            var files = app.getBean(FileStorageService.class);
            byte[] sample = "%PDF-1.7\n%%EOF\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            var file = files.storeGenerated(new ByteArrayInputStream(sample), FileStorageService.FileKind.CERTIFICATE);
            db.update("UPDATE donation SET certificate_path=? WHERE id=?", file.relativePath(), donation);
            var transfer = alice.reply(certificate, null, null, "application/pdf").response;
            require(transfer.statusCode() == 200 && transfer.headers().firstValue("Content-Type").orElse("").startsWith("application/pdf")
                    && java.util.Arrays.equals(transfer.body(), sample), "file stream");
            var validator = app.getBean(ImageValidator.class);
            byte[] webp = java.util.Base64.getDecoder().decode("UklGRhwAAABXRUJQVlA4TA8AAAAvAUAAAAcQ/Y/+ByKi/wEA");
            require(validator.validate(new Upload("image.webp", "image/webp", webp)).equals("webp"), "WebP decoded");
            var preview = new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_RGB);
            for (String format : List.of("png", "jpg")) {
                var bytes = new java.io.ByteArrayOutputStream();
                require(ImageIO.write(preview, format, bytes), "encode test fixture");
                String mime = format.equals("jpg") ? "image/jpeg" : "image/png";
                require(validator.validate(new Upload("image." + format, mime, bytes.toByteArray())).equals(format),
                        "image decoded: " + format);
            }
            try {
                validator.validate(new Upload("image.png", "image/png", webp));
                throw new AssertionError("mismatched image content accepted");
            } catch (BizException e) {
                require(e.resultCode() == ResultCode.INVALID_IMAGE, "invalid image rejected");
            }

            var gate = app.getBean(SchedulerGate.class);
            require(gate.run("qa-lock", () -> require(!gate.run("qa-lock", () -> {}), "double scheduler run rejected")),
                    "first scheduler run acquired");
            int corruptItem = item("qa-corrupt-item", other);
            int corruptOrder = order("qa-corrupt", corruptItem, user, other, 0, null, true);
            db.update("UPDATE item SET status=1,lock_type=NULL,lock_ref_id=NULL WHERE id=?", corruptItem);
            int staleItem = item("qa-stale-item", other);
            int staleOrder = order("qa-stale", staleItem, user, other, 0, null, true);
            int partial = order("qa-partial", item("qa-partial-item", other), user, other, 2, credential, true);
            db.update("UPDATE exchange_order SET from_verified_at=NOW() WHERE id=?", partial);
            jobs.orderTimeout();
            jobs.orderTimeout();
            require(scalar("SELECT order_status FROM exchange_order WHERE id=" + corruptOrder) == 0,
                    "failed timeout rolled back without blocking the next row");
            require(scalar("SELECT order_status FROM exchange_order WHERE id=" + staleOrder) == 4 &&
                    scalar("SELECT status FROM item WHERE id=" + staleItem) == 1, "overdue order and shared lock released");
            require(scalar("SELECT order_status FROM exchange_order WHERE id=" + partial) == 2 &&
                    scalar("SELECT COUNT(*) FROM notify_outbox WHERE event_key LIKE 'order:partial-timeout:" + partial + ":%'") == 2,
                    "partial signoff preserved and sent once");
            db.update("""
                INSERT INTO demand(user_id,demand_type,category_id,title,spec_key,campus,deadline,status)
                VALUES (?,1,11,'QA demand','qa','main',DATE_SUB(NOW(),INTERVAL 1 HOUR),1)
                """, user);
            jobs.demandExpiration();
            jobs.demandExpiration();
            require(scalar("SELECT COUNT(*) FROM demand WHERE status=3") == 1, "demand expiry");
            require(scalar("SELECT COUNT(*) FROM notify_outbox WHERE event_key LIKE 'demand:expired:%'") == 1, "demand event unique");

            int departing = item("qa-departing-item", user);
            db.update("INSERT INTO departure_list(user_id,name,deadline,club_id) VALUES (?,'qa due',DATE_SUB(NOW(),INTERVAL 1 HOUR),1)", user);
            int list = scalar("SELECT MAX(id) FROM departure_list");
            db.update("INSERT INTO departure_item(list_id,item_id,active_item_id,authorized) VALUES (?,?,?,1)", list, departing, departing);
            db.update("INSERT INTO departure_list(user_id,name,deadline) VALUES (?,'qa reminder',DATE_ADD(NOW(),INTERVAL 3 DAY))", user);
            jobs.departureDue();
            jobs.departureDue();
            require(scalar("SELECT COUNT(*) FROM donation WHERE departure_item_id IS NOT NULL AND status=0") == 1 &&
                    scalar("SELECT status FROM departure_list WHERE id=" + list) == 1, "authorized departure conversion");
            require(scalar("SELECT COUNT(*) FROM notify_outbox WHERE event_key LIKE 'departure:remind:%'") == 1,
                    "departure reminder deduplicated");
            db.update("UPDATE item SET created_at=DATE_SUB(NOW(),INTERVAL 1 DAY) WHERE id=?", departing);
            jobs.dailyStatistics();
            jobs.dailyStatistics();
            require(scalar("SELECT COUNT(*) FROM stat_daily WHERE campus='ALL' AND dimension='total'") == 2,
                    "two days aggregated with unique keys");
            require(scalar("SELECT SUM(publish_count) FROM stat_daily WHERE campus='ALL' AND dimension='total'") == 1,
                    "daily aggregate counts facts once across reruns");
            db.update("""
                INSERT INTO notify_outbox(event_key,user_id,notify_type,biz_type,biz_id,payload_json)
                VALUES ('qa-broken-payload',?,'system','qa',1,JSON_OBJECT())
                """, user);
            for (int delay : List.of(1, 5, 15, 0)) {
                jobs.notifyDispatch();
                require(scalar("SELECT status FROM notify_outbox WHERE event_key='qa-broken-payload'") == (delay == 0 ? 3 : 2),
                        "notification retry state");
                if (delay > 0) {
                    int minutes = scalar("SELECT TIMESTAMPDIFF(MINUTE,NOW(),next_retry_at) FROM notify_outbox WHERE event_key='qa-broken-payload'");
                    require(minutes == delay || minutes == delay - 1, "notification retry delay " + delay);
                    db.update("UPDATE notify_outbox SET next_retry_at=NOW() WHERE event_key='qa-broken-payload'");
                }
            }
            require(scalar("SELECT COUNT(*) FROM notify WHERE event_key LIKE 'departure:remind:%'") == 1,
                    "a failed outbox record did not stop other work");
            fileFlows(app, port, directory, alice, bob, user, other, plaintext);
            concurrentApprovals(app, digest);
            var bobSecondSession = new Browser(port);
            bobSecondSession.refreshToken();
            bobSecondSession.login("qa_bob", plaintext);
            app.getBean(SessionManager.class).invalidateUser(other);
            bob.json("/api/notify/list", null, null, 1002);
            bobSecondSession.json("/api/notify/list", null, null, 1002);
            alice.json("/api/logout", "{}", null, 0);
            alice.json("/api/notify/list", null, null, 1002);
        }
        System.out.println("PASS: MVC signatures, JSON, sessions, CSRF, authorization, file download/errors, idempotency and archive, audit rollback, Redis fallback, outbox and scheduled jobs.");
    }

    static void fileFlows(org.springframework.context.ConfigurableApplicationContext app, int port, Path directory,
                          Browser alice, Browser bob, int userId, int bobId, String plaintext) throws Exception {
        byte[] webp = java.util.Base64.getDecoder().decode("UklGRhwAAABXRUJQVlA4TA8AAAAvAUAAAAcQ/Y/+ByKi/wEA");
        var canvas = new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var imageBytes = new java.io.ByteArrayOutputStream();
        ImageIO.write(canvas, "png", imageBytes);
        var firstImage = new Upload("first.webp", "image/webp", webp);
        var secondImage = new Upload("second.png", "image/png", imageBytes.toByteArray());
        String publish = "/api/item/publish";
        String update = "/api/item/update";
        var initial = itemFields(null, List.of());
        int templateId = scalar("SELECT MIN(id) FROM item_template");
        var invalidTemplate = itemFields(null, List.of());
        invalidTemplate.put("templateId", List.of(Integer.toString(templateId)));
        invalidTemplate.put("expectItem", List.of("consignment cannot have an exchange request"));
        multipart(alice, publish, invalidTemplate, List.of(firstImage), "template-still-validated", 1001);
        int baseline = scalar("SELECT COUNT(*) FROM item");
        Path uploadRoot = directory.resolve("upload");
        Path staging = uploadRoot.resolve(".staging");
        Path pictures = uploadRoot.resolve("item");
        multipart(alice, publish, initial, java.util.Collections.nCopies(6, firstImage), "six-photos", 2001);
        multipart(alice, publish, initial, List.of(new Upload("large.webp", "image/webp",
                new byte[ImageValidator.MAX_BYTES + 1])), "photo-too-large", 2001);
        multipart(alice, publish, initial, List.of(firstImage, new Upload("spoof.jpg", "image/jpeg", webp)),
                "mixed-invalid", 2001);
        multipart(alice, publish, initial, List.of(new Upload("wrong.webp", "image/png", webp)), "wrong-mime", 2001);
        multipart(alice, publish, initial, List.of(new Upload("../escape.webp", "image/webp", webp)),
                "upload-traversal", 1001);
        require(filesUnder(pictures) == 0 && filesUnder(staging) == 0 &&
                scalar("SELECT COUNT(*) FROM item") == baseline, "validation failure leaves no item or image");

        var response = multipart(alice, publish, initial, List.of(firstImage, secondImage), "webp-publish", 0);
        require(response.get("status").intValue() == 0, "publishing returns pending status");
        int id = response.get("itemId").intValue();
        var guest = new Browser(port);
        guest.json("/api/item/detail?itemId=" + id, null, null, 1006);
        bob.json("/api/item/detail?itemId=" + id, null, null, 1006);
        alice.json("/api/item/offShelf", "{\"itemId\":" + id + "}", "cannot-off-shelf-pending", 2005);
        require(multipart(alice, publish, initial, List.of(firstImage, secondImage), "webp-publish", 0).equals(response),
                "multipart publication replays only once");
        int first = scalar("SELECT id FROM item_image WHERE item_id=" + id + " AND sort_no=0");
        int second = scalar("SELECT id FROM item_image WHERE item_id=" + id + " AND sort_no=1");
        String firstPath = imagePath(first);
        String secondPath = imagePath(second);
        require(firstPath.matches("upload/item/[0-9]{6}/[A-Za-z0-9_-]{43}\\.webp"), "random monthly WebP path");
        require(secondPath.endsWith(".png") && filesUnder(pictures) == 2 && filesUnder(staging) == 0,
                "whole batch promoted, staging empty");
        var storage = app.getBean(FileStorageService.class);
        try (var downloaded = storage.load(firstPath).getInputStream()) {
            require(java.util.Arrays.equals(downloaded.readAllBytes(), webp), "stored WebP is exact");
        }
        try {
            storage.load("upload/item/../../certificate/file.pdf");
            throw new AssertionError("path traversal accepted");
        } catch (BizException error) {
            require(error.resultCode() == ResultCode.PARAM_ERROR, "storage traversal rejected");
        }
        require(storage.store(firstImage, FileStorageService.FileKind.AVATAR).relativePath().startsWith("upload/avatar/"),
                "avatar shares validated storage");

        multipart(alice, update, itemFields(id, List.of(first, second)), java.util.Collections.nCopies(4, firstImage),
                "edit-total-six", 2001);
        require(alice.json("/api/item/detail?itemId=" + id, null, null, 0).get("images").size() == 2,
                "failed edit preserves active photo order");
        multipart(bob, update, itemFields(id, List.of(second)), List.of(firstImage), "foreign-item-edit", 1003);
        var edit = itemFields(id, List.of(second));
        edit.put("title", List.of("QA edited item"));
        multipart(alice, update, edit, List.of(firstImage), "edit-retain", 0);
        require(scalar("SELECT is_deleted FROM item_image WHERE id=" + first) == 1 &&
                scalar("SELECT sort_no FROM item_image WHERE id=" + second) == 0 &&
                storage.load(firstPath).exists(), "old image retained after replacement and remaining image becomes cover");
        var current = alice.json("/api/item/detail?itemId=" + id, null, null, 0);
        require(current.get("images").get(0).stringValue().equals(secondPath) &&
                alice.json("/api/item/my", null, null, 0).get("list").get(0).get("cover").stringValue().equals(secondPath),
                "detail and list derive cover from sort_no");

        long past = filesUnder(pictures);
        db.execute("CREATE TRIGGER qa_fail_item_image BEFORE INSERT ON item_image FOR EACH ROW SIGNAL SQLSTATE '45000'");
        try {
            multipart(alice, publish, initial, List.of(firstImage), "publish-rollback", 3001);
            var rollback = itemFields(id, List.of(second));
            rollback.put("title", List.of("QA rollback title"));
            multipart(alice, update, rollback, List.of(firstImage), "edit-rollback", 3001);
        } finally {
            db.execute("DROP TRIGGER qa_fail_item_image");
        }
        require(filesUnder(pictures) == past && filesUnder(staging) == 0 &&
                scalar("SELECT COUNT(*) FROM item") == baseline + 1 &&
                alice.json("/api/item/detail?itemId=" + id, null, null, 0).equals(current),
                "DB rollback compensates only newly promoted files");
        int adminId = user("qa_file_admin", app.getBean(BCryptPasswordEncoder.class).encode(plaintext));
        db.update("UPDATE user SET role='admin' WHERE id=?", adminId);
        var states = app.getBean(ItemStateService.class);
        int beforeCredit = scalar("SELECT credit_score FROM user WHERE id=" + userId);
        String event = "SELECT COUNT(*) FROM credit_log WHERE event_key='credit:publish:item:" + id + "'";
        require(scalar(event) == 0, "submission does not award credit");
        require(review(states, adminId, id, false, "") == 1001, "rejection requires reason");
        require(review(states, adminId, id, false, "QA rejection reason") == 0, "admin rejects pending item");
        var rejected = alice.json("/api/item/detail?itemId=" + id, null, null, 0);
        require(rejected.get("status").intValue() == 5 && rejected.get("auditRemark").stringValue().equals("QA rejection reason"),
                "owner can see rejection and reason");
        guest.json("/api/item/detail?itemId=" + id, null, null, 1006);
        int retained = scalar("SELECT id FROM item_image WHERE item_id=" + id + " AND sort_no=1");
        var resubmission = itemFields(id, List.of(second, retained));
        multipart(alice, update, resubmission, List.of(), "resubmit-rejected", 0);
        require(review(states, adminId, id, true, null) == 0, "admin approves pending item");
        var publicItem = guest.json("/api/item/detail?itemId=" + id, null, null, 0);
        require(publicItem.get("status").intValue() == 1 && !publicItem.has("auditRemark"), "approval makes the item public");
        require(scalar(event) == 1 && scalar("SELECT credit_score FROM user WHERE id=" + userId) == beforeCredit + 2,
                "first approval awards +2 once");
        multipart(alice, update, resubmission, List.of(), "resubmit-live", 0);
        require(review(states, adminId, id, true, null) == 0 && scalar(event) == 1
                && scalar("SELECT credit_score FROM user WHERE id=" + userId) == beforeCredit + 2, "reapproval adds no credit");
        bob.json("/api/item/offShelf", "{\"itemId\":" + id + "}", "foreign-off-shelf", 1003);
        require(alice.json("/api/item/offShelf", "{\"itemId\":" + id + "}", "owner-off-shelf", 0)
                .get("status").intValue() == 4, "owner can take a live item off shelf");
        guest.json("/api/item/detail?itemId=" + id, null, null, 1006);
        db.update("""
            INSERT INTO report(reporter_id,target_type,target_id,reason,evidence_json)
            VALUES (?,'item',?,'qa report',JSON_OBJECT('imageId',?))
            """, bobId, id, first);
        alice.json("/api/item/delete", "{\"itemId\":" + id + "}", "delete-photo-owner", 0);
        require(scalar("SELECT is_deleted FROM item WHERE id=" + id) == 1 &&
                scalar("SELECT COUNT(*) FROM item_image WHERE item_id=" + id) == 3 &&
                scalar("SELECT COUNT(*) FROM report WHERE target_id=" + id) == 1 &&
                storage.load(firstPath).exists() && storage.load(secondPath).exists() && filesUnder(pictures) == past,
                "logical item deletion preserves replaced, retained and referenced files");

        var admin = new Browser(port);
        admin.refreshToken();
        admin.login("qa_file_admin", plaintext);
        int qrOrder = order("qa-file-order", item("qa-order-qr", bobId), userId, bobId, 2, UUID.randomUUID().toString(), false);
        String orderQr = "/api/order/qrcode?orderId=" + qrOrder;
        admin.reply(orderQr, null, null, "image/png").expect(1003);
        String credential = qrText(binary(alice.reply(orderQr, null, null, "image/png"), "image/png"));
        require(credential.equals(qrText(binary(bob.reply(orderQr, null, null, "image/png"), "image/png"))),
                "both parties read the same QR without rotating credentials");
        alice.json("/api/order/verify", credential, "signed-file-code-1", 0);
        bob.json("/api/order/verify", credential, "signed-file-code-2", 0);
        alice.reply(orderQr, null, null, "image/png").expect(2005);
        int otherStudent = user("qa_swap_third", app.getBean(BCryptPasswordEncoder.class).encode(plaintext));
        db.update("""
            INSERT INTO swap_group(group_no,campus,status,appointment_at,verify_token_hash,verify_expires_at)
            VALUES ('qa-file-swap','main',2,NOW(),SHA2('test anchor',256),DATE_ADD(NOW(),INTERVAL 1 HOUR))
            """);
        int swap = scalar("SELECT id FROM swap_group WHERE group_no='qa-file-swap'");
        int swapA = item("qa-file-swap-a", userId);
        int swapB = item("qa-file-swap-b", bobId);
        int swapC = item("qa-file-swap-c", otherStudent);
        db.update("""
            INSERT INTO swap_member(group_id,user_id,give_item_id,receive_item_id,confirmed,appointment_ok,arrived_at)
            VALUES (?,?,?,?,1,1,NOW()),(?,?,?,?,1,1,NOW()),(?,?,?,?,1,1,NOW())
            """, swap, userId, swapA, swapB, swap, bobId, swapB, swapC, swap, otherStudent, swapC, swapA);
        String swapQr = "/api/swap/qrcode?groupId=" + swap;
        admin.reply(swapQr, null, null, "image/png").expect(1003);
        require(json.readTree(qrText(binary(alice.reply(swapQr, null, null, "image/png"), "image/png")))
                .get("groupId").intValue() == swap, "swap QR belongs to the selected group");

        db.update("""
            INSERT INTO donation(item_id,donor_id,club_id,active_item_id,status,certificate_status,certificate_no,
                certificate_token_hash,received_by,received_at,warehouse_ref)
            VALUES (?,?,1,?,2,1,'QA-FILE-PDF',SHA2('test anchor',256),?,NOW(),'rack-1')
            """, id, userId, id, adminId);
        int donation = scalar("SELECT id FROM donation WHERE certificate_no='QA-FILE-PDF'");
        String pdfRoute = "/api/donation/certificate/" + donation;
        alice.reply(pdfRoute, null, null, "application/pdf").expect(2020);
        bob.json("/api/donation/certificate/verify?certificateNo=QA-FILE-PDF", null, null, 2020);
        var jobs = app.getBean(ScheduledJobs.class);
        jobs.donationCertificates();
        require(scalar("SELECT certificate_status FROM donation WHERE id=" + donation) == 2,
                "PDF generated after committed receipt");
        String pdfPath = db.queryForObject("SELECT certificate_path FROM donation WHERE id=?", String.class, donation);
        jobs.donationCertificates();
        require(pdfPath.matches("certificate/[0-9]{6}/.*\\.pdf") && pdfPath.equals(db.queryForObject(
                "SELECT certificate_path FROM donation WHERE id=?", String.class, donation)), "certificate output stays fixed");
        try (var pdf = org.apache.pdfbox.Loader.loadPDF(binary(alice.reply(pdfRoute, null, null, "application/pdf"), "application/pdf"))) {
            require(new org.apache.pdfbox.text.PDFTextStripper().getText(pdf).contains("QA-FILE-PDF"),
                    "generated PDF contains the certificate number");
            var resources = pdf.getPage(0).getResources();
            var proof = (org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject)
                    resources.getXObject(resources.getXObjectNames().iterator().next());
            var checked = bob.json("/api/donation/certificate/verify?token=" + qrText(proof.getImage()), null, null, 0);
            require(checked.get("certificateNo").stringValue().equals("QA-FILE-PDF"), "PDF QR proof verifies");
        }

        String xlsx = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        String day = TimeUtil.now().toLocalDate().toString();
        String dayRange = "?from=" + day + "&to=" + day;
        String yesterday = TimeUtil.now().toLocalDate().minusDays(1).toString();
        String stats = "/api/admin/stats/export?from=" + yesterday + "&to=" + yesterday;
        String ledger = "/api/donation/ledger/export" + dayRange;
        bob.reply(stats, null, null, xlsx).expect(1003);
        bob.reply(ledger, null, null, xlsx).expect(1003);
        workbook(admin.reply(stats, null, null, xlsx), xlsx, "日统计", true);
        workbook(admin.reply("/api/admin/log/export", null, null, xlsx), xlsx, "操作日志", true);
        int clubId = user("qa_export_club", app.getBean(BCryptPasswordEncoder.class).encode(plaintext));
        db.update("UPDATE user SET role='club',club_id=1 WHERE id=?", clubId);
        var club = new Browser(port);
        club.refreshToken();
        club.login("qa_export_club", plaintext);
        club.reply(ledger + "&clubId=2", null, null, xlsx).expect(1003);
        workbook(club.reply(ledger, null, null, xlsx), xlsx, "捐赠台账", true);
        require(filesUnder(directory.resolve("backup/export").resolve(day.replace("-", ""))) == 3,
                "authorized XLSX files use daily export directory");
        require(scalar("SELECT COUNT(*) FROM oper_log WHERE operation IN ('export.stats','export.logs','export.ledger')") == 3,
                "three successful export authorizations audited");
        System.out.println("PASS: multipart WebP, size/count/MIME/traversal, retained cover/history, publish/edit rollback, PDF generation/proof, QR and Excel streams.");
    }

    static void concurrentApprovals(org.springframework.context.ConfigurableApplicationContext app, String digest) throws Exception {
        int owner = user("qa_live_cap", digest);
        int admin = scalar("SELECT id FROM user WHERE username='qa_file_admin'");
        for (int number = 0; number < 9; number++) {
            item("qa-live-" + number, owner);
        }
        int first = item("qa-cap-first", owner);
        int second = item("qa-cap-second", owner);
        db.update("UPDATE item SET status=0 WHERE id IN (?,?)", first, second);
        var states = app.getBean(ItemStateService.class);
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var start = new java.util.concurrent.CyclicBarrier(2);
            var outcomes = pool.invokeAll(List.<java.util.concurrent.Callable<Integer>>of(
                    () -> { start.await(); return review(states, admin, first, true, null); },
                    () -> { start.await(); return review(states, admin, second, true, null); }));
            for (var outcome : outcomes) require(outcome.get() == 2003, "nine live plus two pending exceeds quota");
        }
        require(scalar("SELECT COUNT(*) FROM item WHERE status=0 AND owner_id=" + owner) == 2
                && scalar("SELECT COUNT(*) FROM credit_log WHERE user_id=" + owner) == 0,
                "over-quota items stay pending without points");
        require(review(states, admin, second, false, "QA") == 0, "rejection frees quota");
        require(review(states, admin, first, true, null) == 0, "nine live plus one pending is allowed");
        require(scalar("SELECT COUNT(*) FROM item WHERE status=1 AND owner_id=" + owner) == 10
                && scalar("SELECT COUNT(*) FROM credit_log WHERE user_id=" + owner) == 1,
                "one approval publishes the tenth item and awards credit once");
        System.out.println("PASS: item approval and rejection, first +2, off-shelf, and concurrent occupancy limit.");
    }

    static int review(ItemStateService states, int admin, int item, boolean pass, String reason) throws Exception {
        var bind = UserContext.class.getDeclaredMethod("bind", UserContext.Principal.class);
        var clear = UserContext.class.getDeclaredMethod("clear");
        bind.setAccessible(true);
        clear.setAccessible(true);
        bind.invoke(null, new UserContext.Principal(admin, Role.ADMIN, "main", null, 3));
        try {
            return states.review(item, pass, reason).code();
        } catch (BizException failure) {
            return failure.resultCode().code();
        } finally {
            clear.invoke(null);
        }
    }

    static java.util.Map<String, List<String>> itemFields(Integer id, List<Integer> retained) {
        var fields = new java.util.LinkedHashMap<String, List<String>>();
        for (var entry : java.util.Map.of("title", "QA file item", "categoryId", "11", "specKey", "file-qa",
                "conditionLevel", "new", "tradeMode", "consign", "price", "12.50", "campus", "main").entrySet()) {
            fields.put(entry.getKey(), List.of(entry.getValue()));
        }
        if (id != null) {
            fields.put("itemId", List.of(id.toString()));
        }
        if (!retained.isEmpty()) {
            fields.put("keepImageIds", retained.stream().map(Object::toString).toList());
        }
        return fields;
    }

    static JsonNode multipart(Browser user, String path, java.util.Map<String, List<String>> fields,
                              List<Upload> files, String key, int code) throws Exception {
        var bytes = new java.io.ByteArrayOutputStream();
        String boundary = "CampusLoop" + UUID.randomUUID();
        for (var field : fields.entrySet()) {
            for (String value : field.getValue()) {
                bytes.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\""
                        + field.getKey() + "\"\r\n\r\n" + value + "\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
        }
        for (Upload file : files) {
            bytes.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"images\"; filename=\""
                    + file.original() + "\"\r\nContent-Type: " + file.mime() + "\r\n\r\n")
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            bytes.write(file.bytes());
            bytes.write('\r');
            bytes.write('\n');
        }
        bytes.write(("--" + boundary + "--\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + user.port + path))
                .timeout(Duration.ofSeconds(20)).header("Accept", "application/json")
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .header("X-CSRF-Token", user.token).header("Idempotency-Key", key)
                .POST(HttpRequest.BodyPublishers.ofByteArray(bytes.toByteArray())).build();
        return new Reply(user.client.send(request, HttpResponse.BodyHandlers.ofByteArray())).expect(code);
    }

    static String imagePath(int id) {
        return db.queryForObject("SELECT file_path FROM item_image WHERE id=?", String.class, id);
    }

    static long filesUnder(Path folder) throws java.io.IOException {
        if (!java.nio.file.Files.isDirectory(folder)) {
            return 0;
        }
        try (var paths = java.nio.file.Files.walk(folder)) {
            return paths.filter(java.nio.file.Files::isRegularFile).count();
        }
    }

    static byte[] binary(Reply reply, String mime) {
        var response = reply.response;
        require(response.statusCode() == 200 && response.headers().firstValue("Content-Type").orElse("").startsWith(mime),
                "expected " + mime + " at " + response.request().uri().getPath() + ", got "
                        + response.headers().firstValue("Content-Type").orElse("") + " " +
                        (response.headers().firstValue("Content-Type").orElse("").startsWith("application/json")
                                ? new String(response.body(), java.nio.charset.StandardCharsets.UTF_8) : ""));
        return response.body();
    }

    static String qrText(byte[] png) throws Exception {
        return qrText(ImageIO.read(new ByteArrayInputStream(png)));
    }

    static String qrText(java.awt.image.BufferedImage image) throws Exception {
        int width = image.getWidth();
        int height = image.getHeight();
        int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
        var luminance = new com.google.zxing.RGBLuminanceSource(width, height, pixels);
        var bitmap = new com.google.zxing.BinaryBitmap(new com.google.zxing.common.HybridBinarizer(luminance));
        try {
            return new com.google.zxing.MultiFormatReader().decode(bitmap).getText();
        } catch (com.google.zxing.NotFoundException e) {
            return new com.google.zxing.qrcode.QRCodeReader().decode(bitmap,
                    java.util.Map.of(com.google.zxing.DecodeHintType.PURE_BARCODE, true)).getText();
        }
    }

    static void workbook(Reply reply, String mime, String sheet, boolean hasRecords) throws Exception {
        try (var xlsx = org.apache.poi.ss.usermodel.WorkbookFactory.create(new ByteArrayInputStream(binary(reply, mime)))) {
            require(xlsx.getSheet(sheet) != null && xlsx.getSheet(sheet).getRow(0) != null &&
                    (!hasRecords || xlsx.getSheet(sheet).getLastRowNum() > 0), "workbook data: " + sheet);
        }
    }

    static void checkSignatures() throws Exception {
        sameSignature("read", NotifyIdDto.class, NotificationService.class, NotificationServiceImpl.class, NotificationController.class);
        sameSignature("list", NotifyQuery.class, NotificationService.class, NotificationServiceImpl.class, NotificationController.class);
        sameSignature("detail", TemplateIdDto.class, TemplateService.class, TemplateServiceImpl.class, TemplateController.class);
    }

    static void sameSignature(String name, Class<?> arg, Class<?> service, Class<?> implementation, Class<?> controller)
            throws Exception {
        var returns = service.getMethod(name, arg).getGenericReturnType();
        require(returns.equals(implementation.getMethod(name, arg).getGenericReturnType()) &&
                returns.equals(controller.getMethod(name, arg).getGenericReturnType()), "response signature " + name);
    }

    static int user(String name, String digest) {
        db.update("INSERT INTO user(username,public_alias,password_hash,email,role,campus,verify_status) VALUES (?,?,?,?, 'student','main',1)",
                name, name, digest, name + "@example.invalid");
        return scalar("SELECT id FROM user WHERE username='" + name + "'");
    }

    static int item(String name, int owner) {
        db.update("""
            INSERT INTO item(owner_id,category_id,title,spec_key,condition_level,trade_mode,price,campus,status)
            VALUES (?,11,?,'qa','new','consign',10,'main',1)
            """, owner, name);
        return scalar("SELECT MAX(id) FROM item");
    }

    static int order(String number, int item, int from, int to, int status, String token, boolean stale) {
        var now = TimeUtil.now();
        db.update("""
            INSERT INTO exchange_order(order_no,item_id,from_user_id,to_user_id,trade_mode,order_status,
                appointment_at,appointment_from_ok,appointment_to_ok,verify_token_hash,verify_expires_at,created_at)
            VALUES (?,?,?,?,'consign',?,?,?,?,?,?,?)
            """, number, item, from, to, status, status == 2 ? (stale ? now.minusHours(26) : now) : null,
                status == 2 ? 1 : 0, status == 2 ? 1 : 0, token == null ? null : HashUtil.sha256(token),
                now.plusHours(1), stale ? now.minusHours(26) : now);
        int id = scalar("SELECT MAX(id) FROM exchange_order");
        db.update("UPDATE item SET status=2,lock_type='order',lock_ref_id=? WHERE id=?", id, item);
        return id;
    }

    static int scalar(String query) {
        return db.queryForObject(query, Integer.class);
    }

    static void require(boolean passed, String name) {
        if (!passed) throw new AssertionError(name);
    }

    record Upload(String original, String mime, byte[] bytes) implements org.springframework.web.multipart.MultipartFile {
        public String getName() { return "image"; }
        public String getOriginalFilename() { return original; }
        public String getContentType() { return mime; }
        public boolean isEmpty() { return bytes.length == 0; }
        public long getSize() { return bytes.length; }
        public byte[] getBytes() { return bytes.clone(); }
        public java.io.InputStream getInputStream() { return new ByteArrayInputStream(bytes); }
        public void transferTo(java.io.File target) throws java.io.IOException {
            java.nio.file.Files.write(target.toPath(), bytes);
        }
    }

    record Reply(HttpResponse<byte[]> response) {
        JsonNode expect(int code) {
            String type = response.headers().firstValue("Content-Type").orElse("");
            require(response.statusCode() == 200 && type.startsWith("application/json"),
                    response.request().method() + " " + response.request().uri().getPath() +
                    " expected HTTP 200 JSON, got " + response.statusCode() + " " + type);
            JsonNode body = json.readTree(response.body());
            require(body.size() == 3 && body.has("code") && body.has("msg") && body.has("data"), "single Result envelope");
            require(body.get("code").intValue() == code,
                    response.request().uri().getPath() + " expected " + code + " got " + body.get("code"));
            return body.get("data");
        }
    }

    static class Browser {
        final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        final int port;
        String token;

        Browser(int port) { this.port = port; }

        void refreshToken() throws Exception {
            var response = reply("/", null, null, "text/html").response;
            require(response.statusCode() == 200, "JSP returns HTTP 200");
            String page = new String(response.body(), java.nio.charset.StandardCharsets.UTF_8);
            var match = Pattern.compile("name=\"csrf-token\" content=\"([A-Za-z0-9_-]{43})\"").matcher(page);
            require(match.find(), "JSP CSRF token");
            token = match.group(1);
        }

        void login(String name, String password) throws Exception {
            json("/api/login", FoundationSmoke.json.writeValueAsString(java.util.Map.of("username", name, "password", password)), null, 0);
            refreshToken();
        }

        JsonNode json(String path, String body, String key, int code) throws Exception {
            return reply(path, body, key, "application/json").expect(code);
        }

        Reply reply(String path, String body, String key, String accept) throws Exception {
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                    .timeout(Duration.ofSeconds(8)).header("Accept", accept);
            if (body != null) {
                request.POST(HttpRequest.BodyPublishers.ofString(body)).header("Content-Type", "application/json");
                if (token != null) request.header("X-CSRF-Token", token);
                if (key != null) request.header("Idempotency-Key", key);
            }
            return new Reply(client.send(request.build(), HttpResponse.BodyHandlers.ofByteArray()));
        }
    }
}
