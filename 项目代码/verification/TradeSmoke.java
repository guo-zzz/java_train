import edu.csu.campusloop.CampusLoopApplication;
import edu.csu.campusloop.util.TimeUtil;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import javax.sql.DataSource;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Run once against a fresh, seeded local QA database. Never use a shared schema. */
class TradeSmoke extends FoundationSmoke {
    public static void main(String[] args) throws Exception {
        String url = System.getenv("CAMPUS_QA_JDBC_URL");
        require(url != null && url.matches("jdbc:mysql://127\\.0\\.0\\.1:\\d+/campus_loop_qa_[0-9a-f]+\\?.+"), "scratch schema");
        String scope;
        try (var con = java.sql.DriverManager.getConnection(url, System.getenv("CAMPUS_QA_DB_USER"), System.getenv("CAMPUS_QA_DB_PASSWORD"));
             var command = con.createStatement();
             var row = command.executeQuery("SELECT accept_scope FROM club WHERE id=1")) {
            require(row.next(), "seeded first club");
            scope = edu.csu.campusloop.util.HashUtil.sha256(row.getString(1));
        }
        Path path = Path.of(System.getenv("CAMPUS_QA_STORAGE"));
        for (var sub : List.of("upload", "certificate", "backup")) java.nio.file.Files.createDirectories(path.resolve(sub));
        try (var app = new SpringApplicationBuilder(CampusLoopApplication.class).run(
                "--spring.profiles.active=test", "--spring.datasource.url=" + url,
                "--spring.datasource.username=" + System.getenv("CAMPUS_QA_DB_USER"),
                "--spring.datasource.password=" + System.getenv().getOrDefault("CAMPUS_QA_DB_PASSWORD", ""),
                "--spring.data.redis.port=1", "--spring.data.redis.connect-timeout=200ms",
                "--campus-loop.storage.upload=" + path.resolve("upload"),
                "--campus-loop.storage.certificate=" + path.resolve("certificate"),
                "--campus-loop.storage.backup=" + path.resolve("backup"),
                "--campus-loop.storage.signing-key=" + Base64.getEncoder().encodeToString(new java.security.SecureRandom().generateSeed(32)),
                "--campus-loop.jobs.departure-scopes[1].scope-sha256=" + scope,
                "--campus-loop.jobs.departure-scopes[1].category-ids=11",
                "--campus-loop.jobs.enabled=false")) {
            json = app.getBean(ObjectMapper.class);
            db = new JdbcTemplate(app.getBean(DataSource.class));
            int port = Integer.parseInt(app.getEnvironment().getRequiredProperty("local.server.port"));
            String pass = UUID.randomUUID().toString().substring(0,16);
            String hash = app.getBean(BCryptPasswordEncoder.class).encode(pass);
            Browser[] client = new Browser[4];
            int[] ids = new int[4];
            for (int i=0; i<4; i++) {
                String name = "tradeqa" + i;
                ids[i] = user(name, hash);
                if (i==3) db.update("UPDATE user SET role='admin' WHERE id=?", ids[i]);
                client[i] = new Browser(port);
                client[i].refreshToken();
                client[i].login(name, pass);
            }
            var a = client[0];
            var b = client[1];
            var c = client[2];
            for (var session : client) {
                var page = session.reply("/pages/trade",null,null,"text/html").response();
                require(page.statusCode()==200 && new String(page.body()).contains("id=\"trade\""),"trade page");
            }
            int book = item("book", ids[1]);
            db.update("INSERT INTO demand(user_id,demand_type,category_id,title,spec_key,campus,deadline,status) " +
                    "VALUES (?,1,11,'test book','qa','main',DATE_ADD(NOW(),INTERVAL 2 DAY),1)",ids[0]);
            int demand=scalar("SELECT MAX(id) FROM demand");
            db.update("INSERT INTO demand_match(demand_id,item_id,supplier_id,source,status,match_reason) VALUES (?,?,?,1,1,'qa')",
                    demand,book,ids[1]);
            var buy = Map.of("tradeMode","consign","itemId",book,"demandId",demand);
            post(b,"order/create",buy,2007);
            int id = post(a,"order/create",buy,0).get("orderId").intValue();
            post(c,"order/create",buy,2004);
            var order = Map.of("orderId",id);
            c.json("/api/order/detail?orderId="+id,null,null,1003);
            post(a,"order/finish",order,2005);
            post(b,"order/confirm",Map.of("orderId",id,"agreedPrice","9.50"),0);
            require(a.json("/api/order/detail?orderId="+id,null,null,0).get("agreedPrice").asString().equals("9.50"),"money");
            a.json("/api/order/my?role=from",null,null,0);
            var day = TimeUtil.now().toLocalDate().plusDays(1);
            post(a,"order/appoint",Map.of("orderId",id,"appointmentAt",day.plusDays(3)+" 10:00:00","tradePlace","lib_main"),2021);
            post(a,"order/appoint",Map.of("orderId",id,"appointmentAt",day+" 10:00:00","tradePlace","lib_south"),2021);
            var slot = Map.of("orderId",id,"appointmentAt",day+" 10:00:00","tradePlace","lib_main");
            post(a,"order/appoint",slot,0);
            post(b,"order/appoint",Map.of("orderId",id,"appointmentAt",day+" 10:30:00","tradePlace","lib_main"),0);
            require(scalar("SELECT appointment_from_ok FROM exchange_order WHERE id="+id)==0,"reset");
            post(b,"order/appoint",slot,0);
            post(a,"order/appoint",slot,0);
            int rival = post(c,"order/create",Map.of("tradeMode","consign","itemId",item("other",ids[1])),0).get("orderId").intValue();
            post(b,"order/confirm",Map.of("orderId",rival,"agreedPrice",10),0);
            post(c,"order/appoint",Map.of("orderId",rival,"appointmentAt",day+" 10:00:00","tradePlace","lib_main"),2021);
            post(c,"order/cancel",Map.of("orderId",rival),0);
            var qr = qrText(binary(a.reply("/api/order/qrcode?orderId="+id,null,null,"image/png"),"image/png"));
            post(a,"order/verify",Map.of("orderId",id,"verifyCode","wrong"),2011);
            var first = a.json("/api/order/verify",qr,"test-key-1",0);
            a.json("/api/order/verify",qr.replace("verifyCode\":\"","verifyCode\":\"x"),"test-key-1",2028);
            post(b,"order/cancel",order,2005);
            var clock = app.getBean(edu.csu.campusloop.service.impl.ScheduledBusinessService.class);
            clock.closeOrder(id, TimeUtil.now().plusDays(5));
            require(scalar("SELECT order_status FROM exchange_order WHERE id="+id)==2,"partial stays locked");
            // Force the last outbox insert to fail, after item, demand and credit updates.
            db.execute("CREATE TRIGGER fail_notify BEFORE INSERT ON notify_outbox FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='qa'");
            try {
                b.json("/api/order/verify",qr,"rollback",3001);
                require(scalar("SELECT status FROM demand WHERE id="+demand)==1,"demand rollback");
                require(scalar("SELECT status FROM item WHERE id="+book)==2,"item rollback");
                require(scalar("SELECT COUNT(*) FROM credit_log WHERE user_id="+ids[1])==0,"credit rollback");
                require(scalar("SELECT COUNT(*) FROM notify_outbox WHERE event_key LIKE 'order:finish:"+id+":%'")==0,"outbox rollback");
            } finally {
                db.execute("DROP TRIGGER fail_notify");
            }
            try (var pool=Executors.newVirtualThreadPerTaskExecutor()) {
                var gate=new CyclicBarrier(2);
                var cancel=pool.submit(()->{ gate.await(); return post(a,"order/cancel",order,2005); });
                var finish=pool.submit(()->{ gate.await(); return b.json("/api/order/verify",qr,"test-key-2",0); });
                cancel.get();
                finish.get();
            }
            require(scalar("SELECT status FROM demand WHERE id="+demand)==2,"demand fulfilled");
            require(scalar("SELECT status FROM demand_match WHERE demand_id="+demand)==3,"match fulfilled");
            require(first.equals(a.json("/api/order/verify",qr,"test-key-3",0)),"replay");
            post(a,"order/finish",order,0);
            post(a,"order/cancel",order,2005);
            var rating = Map.of("orderId",id,"rating",5);
            post(a,"review/submit",rating,0);
            post(a,"review/submit",rating,2009);
            post(b,"review/submit",rating,0);
            a.json("/api/review/list?targetUserId="+ids[1],null,null,0);
            var log = a.json("/api/credit/log",null,null,0).get("list").get(0).get("creditLogId").intValue();
            var appeal = Map.of("creditLogId",log,"reason","qa");
            int aid = post(a,"credit/appeal",appeal,0).get("appealId").intValue();
            post(a,"credit/appeal",appeal,2023);
            client[3].json("/api/credit/appeal/list?status=0",null,null,0);
            var audit = Map.of("appealId",aid,"pass",true);
            post(client[3],"admin/credit/appeal/audit",audit,0);
            post(client[3],"admin/credit/appeal/audit",audit,2005);
            require(scalar("SELECT credit_score FROM user WHERE id="+ids[0])==105,"reversal");
            int[] things = new int[3];
            for (int i=0;i<3;i++) {
                things[i]=item("thing"+i,ids[i]);
                db.update("UPDATE item SET trade_mode='exchange',price=NULL,expect_item=? WHERE id=?", "thing"+((i+1)%3),things[i]);
            }
            var exchange=Map.of("tradeMode","exchange","itemId",things[1],"offerItemId",things[0]);
            int pair=post(a,"order/create",exchange,0).get("orderId").intValue();
            require(scalar("SELECT COUNT(*) FROM item WHERE lock_type='order' AND lock_ref_id="+pair)==2,"pair reserved");
            clock.closeOrder(pair,TimeUtil.now().plusHours(25));
            clock.closeOrder(pair,TimeUtil.now().plusHours(26));
            require(scalar("SELECT COUNT(*) FROM item WHERE lock_ref_id="+pair+" AND lock_type='order'")==0,"expired");
            int oldGroup=post(a,"swap/match",Map.of("campus","main"),0).get("groupId").intValue();
            post(a,"swap/match",Map.of("campus","main"),2019);
            for (int i=0;i<2;i++) post(client[i],"swap/confirm",Map.of("groupId",oldGroup,"giveItemId",things[i],"receiveItemId",things[i+1]),0);
            var last=Map.of("groupId",oldGroup,"giveItemId",things[2],"receiveItemId",things[0]);
            int taken=post(a,"order/create",exchange,0).get("orderId").intValue();
            post(c,"swap/confirm",last,2004);
            require(scalar("SELECT SUM(confirmed) FROM swap_member WHERE group_id="+oldGroup)==2,"third confirmation rollback");
            post(a,"order/cancel",Map.of("orderId",taken),0);
            post(c,"swap/confirm",last,0);
            post(a,"swap/cancel",Map.of("groupId",oldGroup),0);
            require(scalar("SELECT COUNT(*) FROM swap_member WHERE active_item_id IS NOT NULL AND group_id="+oldGroup)==0,"release group");
            int gid=post(a,"swap/match",Map.of("campus","main"),0).get("groupId").intValue();
            var group=Map.of("groupId",gid);
            for (int i=0;i<3;i++) {
                client[i].json("/api/swap/candidates?campus=main",null,null,0);
                post(client[i],"swap/confirm",Map.of("groupId",gid,"giveItemId",things[i],"receiveItemId",things[(i+1)%3]),0);
            }
            a.json("/api/swap/detail?groupId="+gid,null,null,0);
            for (int i=0;i<3;i++) post(client[i],"swap/appoint",Map.of("groupId",gid,"appointmentAt",day+" 11:00:00","tradePlace","lib_main"),0);
            var swaps=app.getBean(edu.csu.campusloop.service.impl.SwapLifecycle.class);
            var scan=app.getBean(edu.csu.campusloop.mapper.SwapGroupMapper.class);
            require(scan.dueIds(TimeUtil.now().plusDays(4),50).contains(gid),"due group");
            var code=qrText(binary(a.reply("/api/swap/qrcode?groupId="+gid,null,null,"image/png"),"image/png"));
            a.json("/api/swap/verify",code,"before-arrival",2005);
            for (int i=0;i<3;i++) post(client[i],"swap/arrive",group,0);
            a.json("/api/swap/verify",code,"after-arrival",0);
            post(b,"swap/cancel",group,2005);
            swaps.timeout(gid,TimeUtil.now().plusDays(4));
            require(!scan.dueIds(TimeUtil.now().plusDays(4),50).contains(gid),"manual review only once");
            require(scalar("SELECT COUNT(*) FROM item WHERE lock_type='swap' AND lock_ref_id="+gid)==3,"partial swap held");
            try (var ex=Executors.newVirtualThreadPerTaskExecutor()) {
                var left=ex.submit(()->b.json("/api/swap/verify",code,"second",0));
                var right=ex.submit(()->c.json("/api/swap/verify",code,"third",0));
                left.get();
                right.get();
            }
            post(a,"review/submit",Map.of("swapGroupId",gid,"rating",4),0);
            require(scalar("SELECT credit_score FROM user WHERE id="+ids[1])==113,"cross-mode window");
            require(scalar("SELECT COUNT(*) FROM credit_log WHERE event_key LIKE 'swap:%:complete'")==3,"three awards");
            // Two concurrent orders for one item, followed by two independent reviews of the same supplier.
            int single = item("race",ids[1]);
            var request=json.writeValueAsString(Map.of("tradeMode","consign","itemId",single));
            try (var pool=Executors.newVirtualThreadPerTaskExecutor()) {
                var one=pool.submit(()->a.reply("/api/order/create",request,"race-a","application/json"));
                var two=pool.submit(()->c.reply("/api/order/create",request,"race-c","application/json"));
                var codes=new TreeSet<Integer>();
                for (var result : List.of(one.get(), two.get())) codes.add(json.readTree(result.response().body()).get("code").intValue());
                require(codes.equals(Set.of(0,2004)),"only one winner");
                int[] done=new int[2];
                for(int i=0;i<2;i++) {
                    db.update("INSERT INTO exchange_order(order_no,item_id,from_user_id,to_user_id,trade_mode,order_status,finished_at) " +
                            "VALUES (?,?,?,?,'consign',3,NOW())","fixture"+i,item("review"+i,ids[1]),ids[2],ids[1]);
                    done[i]=scalar("SELECT MAX(id) FROM exchange_order");
                }
                var firstReview=pool.submit(()->post(c,"review/submit",Map.of("orderId",done[0],"rating",4),0));
                var secondReview=pool.submit(()->post(c,"review/submit",Map.of("orderId",done[1],"rating",5),0));
                firstReview.get();
                secondReview.get();
                require(scalar("SELECT COUNT(*) FROM review WHERE from_user_id="+ids[2])==2,"both reviews saved");
                require(scalar("SELECT credit_score FROM user WHERE id="+ids[1])==116,"one concurrent award");
            }
            for(int i=0;i<3;i++) {
                things[i]=item("new"+i,ids[i]);
                db.update("UPDATE item SET trade_mode='exchange',price=NULL,expect_item=? WHERE id=?", "new"+((i+1)%3),things[i]);
            }
            int absent=post(a,"swap/match",Map.of("campus","main"),0).get("groupId").intValue();
            for(int i=0;i<3;i++) post(client[i],"swap/confirm",Map.of("groupId",absent,
                    "giveItemId",things[i],"receiveItemId",things[(i+1)%3]),0);
            for(int i=0;i<3;i++) post(client[i],"swap/appoint",Map.of("groupId",absent,
                    "appointmentAt",day+" 15:00:00","tradePlace","lib_main"),0);
            post(a,"swap/arrive",Map.of("groupId",absent),0);
            swaps.timeout(absent,TimeUtil.now().plusDays(4));
            require(scalar("SELECT status FROM swap_group WHERE id="+absent)==4,"absent group closed");
            require(scalar("SELECT COUNT(*) FROM item WHERE lock_type='swap' AND lock_ref_id="+absent)==0,"absent group released");
            int late=order("late",item("late",ids[1]),ids[0],ids[1],2,"expired",true);
            clock.closeOrder(late,TimeUtil.now());
            require(scalar("SELECT credit_score FROM user WHERE id="+ids[1])==116,"no timeout penalty");
            var proof=Map.of("orderId",late,"party","to","evidence","QA-01");
            post(a,"admin/order/breach",proof,1003);
            post(client[3],"admin/order/breach",proof,0);
            post(client[3],"admin/order/breach",proof,2005);
            require(scalar("SELECT credit_score FROM user WHERE id="+ids[1])==106,"confirmed breach");
            try (var pool=Executors.newVirtualThreadPerTaskExecutor()) {
                int cross=item("cross",ids[1]);
                var donate=json.writeValueAsString(Map.of("itemId",cross,"clubId",1));
                var trade=json.writeValueAsString(Map.of("itemId",cross,"tradeMode","consign"));
                var tradeResult=pool.submit(()->a.reply("/api/order/create",trade,"cross-1","application/json"));
                var donateResult=pool.submit(()->b.reply("/api/donation/apply",donate,"cross-2","application/json"));
                int tc=json.readTree(tradeResult.get().response().body()).get("code").intValue();
                int dc=json.readTree(donateResult.get().response().body()).get("code").intValue();
                require(tc==0 && (dc==2004 || dc==2008) || tc==2004 && dc==0,"cross lock: "+tc+" / "+dc);
                require(scalar("SELECT (SELECT COUNT(*) FROM exchange_order WHERE item_id="+cross+")+"+
                        "(SELECT COUNT(*) FROM donation WHERE item_id="+cross+")")==1,"no losing records");
                int owner=user("quota_race",hash);
                for(int i=0;i<9;i++) item("live"+i,owner);
                var boundary=new org.springframework.transaction.support.TransactionTemplate(
                        app.getBean(org.springframework.transaction.PlatformTransactionManager.class));
                var states=app.getBean(edu.csu.campusloop.service.impl.ItemStateService.class);
                var barrier=new CyclicBarrier(2);
                Callable<Integer> submit=()->{
                    barrier.await();
                    try {
                        return boundary.execute(tx->{
                            states.requirePublishQuota(owner);
                            db.update("INSERT INTO item(owner_id,category_id,title,spec_key,condition_level,trade_mode,price,campus,status) " +
                                    "VALUES (?,11,'quota','qa','new','consign',10,'main',0)",owner);
                            return 0;
                        });
                    } catch (edu.csu.campusloop.common.BizException e) {
                        return e.resultCode().code();
                    }
                };
                var u=pool.submit(submit);
                var v=pool.submit(submit);
                require(new TreeSet<>(List.of(u.get(),v.get())).equals(Set.of(0,2003)),"one quota winner");
                db.update("UPDATE item SET status=2,lock_type='order',lock_ref_id=9999 WHERE owner_id=? AND status=1 LIMIT 1",owner);
                try {
                    boundary.executeWithoutResult(tx->states.requirePublishQuota(owner));
                    throw new AssertionError("8 live + pending + locked must block");
                } catch (edu.csu.campusloop.common.BizException e) {
                    require(e.resultCode().code()==2003,"locked item counts");
                }
                db.update("UPDATE item SET status=1,lock_type=NULL,lock_ref_id=NULL WHERE owner_id=? AND status=2",owner);
            }
            for (String key : List.of("skill","demand","chat")) {
                var page = a.reply("/pages/modules/"+key,null,null,"text/html").response();
                require(page.statusCode()==200 && new String(page.body()).contains("id=\"community\""), key);
            }
            int sa=post(a,"skill/publish",Map.of("name","Piano","skillType",0),0).get("skillId").intValue();
            int sb=post(b,"skill/publish",Map.of("name","Piano","skillType",1),0).get("skillId").intValue();
            post(b,"skill/close",Map.of("skillId",sb),0);
            require(b.json("/api/skill/list?scope=mine",null,null,0).get("total").intValue()==1,"private skill");
            require(a.json("/api/skill/list?ownerId="+ids[1],null,null,0).get("list").get(0).get("skillId").intValue()==sa,"public skill");
            post(b,"skill/update",Map.of("skillId",sb,"status",1),0);
            int invitation=post(a,"skill/invite",Map.of("targetSkillId",sb,"offerSkillId",sa),0).get("invitationId").intValue();
            b.json("/api/skill/invitation/list?role=to",null,null,0);
            post(b,"skill/invitation/respond",Map.of("invitationId",invitation,"action","accept"),0);
            post(a,"skill/invitation/finish",Map.of("invitationId",invitation),0);
            require(post(b,"skill/invitation/finish",Map.of("invitationId",invitation),0).get("status").intValue()==2,"skill complete");
            require(a.json("/api/skill/list",null,null,0).get("list").get(0).get("mine").asBoolean()==false,"other skill");
            require(b.json("/api/skill/list",null,null,0).get("list").get(0).get("mine").asBoolean(),"own skill");
            int goods=item("calculus",ids[1]);
            db.update("UPDATE item SET spec_key='math-v2' WHERE id=?",goods);
            demand=post(a,"demand/publish",Map.of("demandType",1,"categoryId",11,"title","Calculus book",
                    "specKey","math-v2","campus","main","deadline",TimeUtil.now().plusDays(3).format(
                    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))),0).get("demandId").intValue();
            post(client[3],"admin/demand/audit",Map.of("demandId",demand,"pass",true),0);
            require(a.json("/api/demand/matches?scope=mine&demandId="+demand,null,null,0).get("total").intValue()==1,"auto match");
            var matching=app.getBean(edu.csu.campusloop.service.impl.DemandMatching.class);
            db.update("UPDATE demand_match SET status=4 WHERE demand_id=?",demand);
            matching.reconcile(100);
            matching.reconcile(100);
            require(scalar("SELECT COUNT(*) FROM demand_match WHERE status=0 AND demand_id="+demand)==1,"match repair");
            post(b,"demand/respond",Map.of("demandId",demand,"itemId",goods),0);
            require(scalar("SELECT COUNT(*) FROM demand WHERE first_response_at IS NOT NULL AND id="+demand)==1,"response");
            for (var route : List.of("demand/list?scope=hot","demand/hot?campus=main","item/recommend","item/hot?campus=main"))
                a.json("/api/"+route,null,null,0);
            require(a.json("/api/demand/list?scope=mine",null,null,0).get("list").get(0).get("mine").asBoolean(),"own demand");
            int accent=item("accent",ids[1]);
            db.update("UPDATE item SET spec_key='cafe' WHERE id=?",accent);
            var deadline=TimeUtil.now().plusDays(2).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            int accentDemand=post(a,"demand/publish",Map.of("demandType",1,"categoryId",11,"title","Accent book",
                    "specKey","café","campus","main","deadline",deadline),0).get("demandId").intValue();
            post(client[3],"admin/demand/audit",Map.of("demandId",accentDemand,"pass",true),0);
            require(scalar("SELECT COUNT(*) FROM demand_match WHERE demand_id="+accentDemand)==0,"accent not matched");
            post(b,"demand/respond",Map.of("demandId",accentDemand,"itemId",accent),2017);
            post(a,"order/create",Map.of("demandId",accentDemand,"itemId",accent,"tradeMode","consign"),2017);
            db.update("UPDATE item SET spec_key='Ａ４' WHERE id=?",accent);
            db.update("UPDATE demand SET spec_key='a4' WHERE id=?",accentDemand);
            matching.reconcile(100);
            require(scalar("SELECT COUNT(*) FROM demand_match WHERE demand_id="+accentDemand)==1,"width matched");
            post(b,"demand/respond",Map.of("demandId",accentDemand,"itemId",accent),0);
            post(a,"order/create",Map.of("demandId",accentDemand,"itemId",accent,"tradeMode","consign"),0);
            int session=post(a,"chat/open",Map.of("contextType","item","contextId",goods),0).get("sessionId").intValue();
            int message=post(a,"chat/send",Map.of("sessionId",session,"content","Is this available?",
                    "clientMessageId",UUID.randomUUID().toString()),0).get("messageId").intValue();
            b.json("/api/chat/messages?sessionId="+session,null,null,0);
            post(b,"chat/read",Map.of("sessionId",session,"lastReadMessageId",message),0);
            var report=Map.of("targetType","chat_message","targetId",message,"reason","QA");
            post(c,"report/submit",report,1003);
            post(b,"report/submit",report,0);
            post(b,"chat/block",Map.of("sessionId",session,"action","block"),0);
            post(b,"chat/block",Map.of("sessionId",session,"action","unblock"),0);
            // 独立于统计夹具，以真实业务入口建立三种状态，再模拟时钟推进。
            for (int phase=0; phase<=2; phase++) {
                int timedItem=item("timed"+phase,ids[1]);
                int timedOrder=post(a,"order/create",Map.of("itemId",timedItem,"tradeMode","consign"),0)
                        .get("orderId").intValue();
                if (phase>0) post(b,"order/confirm",Map.of("orderId",timedOrder,"agreedPrice","10.00"),0);
                if (phase==2) {
                    var appointment=Map.of("orderId",timedOrder,"appointmentAt",day+" 15:30:00","tradePlace","lib_main");
                    post(a,"order/appoint",appointment,0);
                    post(b,"order/appoint",appointment,0);
                }
                require(scalar("SELECT order_status FROM exchange_order WHERE id="+timedOrder)==phase,"before timeout");
                clock.closeOrder(timedOrder,TimeUtil.now().plusDays(4));
                clock.closeOrder(timedOrder,TimeUtil.now().plusDays(5));
                require(scalar("SELECT order_status FROM exchange_order WHERE id="+timedOrder)==4,"after timeout");
                require(scalar("SELECT COUNT(*) FROM item WHERE status=1 AND lock_type IS NULL AND lock_ref_id IS NULL AND id="+timedItem)==1,"timeout unlock");
            }
            System.out.println("TRADE SMOKE PASS");
        }
    }

    static JsonNode post(Browser b,String path,Object body,int code) throws Exception {
        return b.json("/api/"+path,json.writeValueAsString(body),UUID.randomUUID().toString(),code);
    }
}
