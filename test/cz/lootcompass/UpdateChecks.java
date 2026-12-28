package cz.lootcompass;

import java.nio.file.Files;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

final class UpdateChecks {
    private static String release(String version,String file) {
        return """
                {"tag_name":"v%s","draft":false,"prerelease":false,
                 "assets":[{"state":"uploaded","size":1000,"name":"lootcompass-%s.jar"}]}
                """.formatted(version,file);
    }
    static void run() throws Exception {
        trackerChecks();
        String prefix=Platform.ID+"-";
        String old=release("1.6.1",prefix+"1.6.1+mc26.3");
        String good=release("1.10.0",prefix+"1.10.0+mc26.3");
        String generic=release("1.6.3","1.6.3+mc26.3");
        assert (UpdateChecker.latest("["+generic+"]","26.3")!=null)==Platform.ID.equals("fabric");
        String multi="""
                [{"tag_name":"v1.6.4","assets":[
                    {"state":"uploaded","size":1000,"name":"lootcompass-forge-1.6.4+mc26.3.jar"},
                    {"state":"uploaded","size":1000,"name":"lootcompass-neoforge-1.6.4+mc26.3.jar"},
                    {"state":"uploaded","size":1000,"name":"lootcompass-fabric-1.6.4+mc26.3.jar"}]}]
                """;
        assert UpdateChecker.latest(multi,"26.3").name().equals("lootcompass-"+prefix+"1.6.4+mc26.3.jar");
        for (String id:new String[]{"fabric","forge","neoforge"}) {
            String single=release("1.6.4",id+"-1.6.4+mc26.3");
            assert (UpdateChecker.latest("["+single+"]","26.3")!=null)==Platform.ID.equals(id);
        }
        String[] invalid={
            release("4.1.0",prefix+"4.1.0+mc26.4"),
            release("4.1.0",prefix+"4.1.1+mc26.3"),
            release("4.1.0-beta.3",prefix+"4.1.0-beta.3+mc26.3"),
            release("4.1.0",prefix+"4.1.0+mc26.3-sources"),
            good.replace("\"draft\":false","\"draft\":true"),
            good.replace("\"prerelease\":false","\"prerelease\":true"),
            good.replace("uploaded","starter"),
            good.replace("1000","0"),
            good.replace("v1.10.0","v1.10.0/../../elsewhere"),
            "{}","null"
        };
        assert UpdateChecker.latest("["+String.join(",",invalid)+"]","26.3")==null;
        String data="["+String.join(",",invalid)+","+good+","+old+"]";
        assert "1.10.0".equals(UpdateChecker.latest(data,"26.3").version());
        assert "4.1.0".equals(UpdateChecker.latest(data,"26.4").version());
        assert !UpdateChecker.latest(data,"26.3").installable("26.3");
        assert UpdateChecker.compare("1.10.0","1.9.9")>0;
        assert UpdateChecker.compare("1.6.2","1.6.2")==0;
        assert UpdateChecker.githubRelease("1.6.10").toString().equals("https://github.com/kibubek/gc-lootruns-mod/releases/tag/v1.6.10");
        try {
            UpdateChecker.githubRelease("1.2.3/../test");
            throw new AssertionError("Invalid browser link accepted");
        } catch (IllegalArgumentException expected) {}
        try {
            UpdateChecker.releaseUrl("../test");
            throw new AssertionError("Invalid tag accepted");
        } catch (IllegalArgumentException expected) {}

        var game=new LinkedBlockingQueue<Runnable>();
        var calls=new AtomicInteger();
        var clock=new AtomicLong();
        String verified=data.replace("\"size\":1000", "\"size\":1000,\"digest\":\"sha256:"+"a".repeat(64)+"\"");
        var reply=new AtomicReference<>(new UpdateChecker.Response(200,verified));
        var checker=new UpdateChecker("1.6.2+mc26.3","26.3",()->{
            calls.incrementAndGet();
            return reply.get();
        },clock::get);
        assert checker.installed.equals("1.6.2") && checker.waitSeconds()==0;
        checker.check(game::add,false);
        checker.check(game::add,true);
        assert checker.state()==UpdateChecker.State.CHECKING;
        game.poll(5,TimeUnit.SECONDS).run();
        assert calls.get()==1 && checker.state()==UpdateChecker.State.AVAILABLE;
        assert checker.download().installable("26.3")==JarUpdate.SUPPORTED;
        if (JarUpdate.SUPPORTED) {
            assert checker.releaseUrl().toString().equals("https://github.com/kibubek/gc-lootruns-mod/releases/tag/v1.10.0");
        } else {
            assert checker.releaseUrl().toString().equals("https://www.curseforge.com/minecraft/mc-mods/gatecraft-loot-runs/files/all");
            checker.install(game::add,checker.download(),message->{throw new AssertionError(message);});
            assert checker.state()==UpdateChecker.State.AVAILABLE && game.isEmpty();
        }
        assert "1.10.0".equals(checker.takeNotice()) && checker.takeNotice()==null;
        checker.check(game::add,false);
        checker.check(game::add,true);
        assert checker.state()==UpdateChecker.State.AVAILABLE && checker.waitSeconds()==60;
        clock.addAndGet(60_000);
        checker.check(game::add,false);
        assert checker.state()==UpdateChecker.State.AVAILABLE;
        checker.check(game::add,true);
        game.poll(5,TimeUnit.SECONDS).run();
        assert checker.takeNotice()==null && calls.get()==2;
        clock.addAndGet(6*3600_000);
        reply.set(new UpdateChecker.Response(200,"["+old+"]"));
        checker.check(game::add,false);
        game.poll(5,TimeUnit.SECONDS).run();
        assert checker.available()==null && checker.state()==UpdateChecker.State.CURRENT;
        for (var bad:new UpdateChecker.Response[]{new UpdateChecker.Response(200,"{invalid"),
                new UpdateChecker.Response(200,"[]"),new UpdateChecker.Response(500,null),new UpdateChecker.Response(429,null)}) {
            clock.addAndGet(3600_000);
            reply.set(bad);
            checker.check(game::add,true);
            game.poll(5,TimeUnit.SECONDS).run();
            assert checker.takeNotice()==null;
            assert checker.state()==(bad.code()==429?UpdateChecker.State.LIMITED:UpdateChecker.State.FAILED);
        }
        assert checker.waitSeconds()==3600;
        var file=Files.createTempFile("update-preference",".json");
        try {
            Files.writeString(file,"{\"zones\":{}}");
            var book=Book.read(file);
            assert !book.disableUpdateChecks;
            book.disableUpdateChecks=true;
            book.save(file);
            assert Book.read(file).disableUpdateChecks;
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(file.resolveSibling(file.getFileName()+".bak"));
        }
        System.out.println("OK: compatible releases, notice deduplication, offline, cooldowns and saved preferences");
    }
    private static void trackerChecks() throws Exception {
        var clock=new AtomicLong();
        var game=new LinkedBlockingQueue<Runnable>();
        String current=release("1.6.9",Platform.ID+"-1.6.9+mc26.3");
        String next=release("1.6.10",Platform.ID+"-1.6.10+mc26.3");
        var reply=new AtomicReference<>(new UpdateChecker.Response(200,"["+current+"]"));
        var checker=new UpdateChecker("1.6.9+mc26.3","26.3",reply::get,clock::get);
        checker.checkAutomatically(game::add,null);
        game.poll(5,TimeUnit.SECONDS).run();
        assert checker.state()==UpdateChecker.State.CURRENT;
        clock.addAndGet(30_000);
        for (String bad:new String[]{null,"","1.6.9","1.6.8","v1.6.10","1.6.10-beta","1.6.10/../test",
                "https://example.org","1.06.10","9999999999.1.0"}) {
            checker.checkAutomatically(game::add,bad);
            assert checker.state()==UpdateChecker.State.CURRENT;
        }
        // The tracker is ahead of the repository. No notification until a matching file exists.
        checker.checkAutomatically(game::add,"1.6.10");
        game.poll(5,TimeUnit.SECONDS).run();
        assert checker.takeNotice()==null;
        reply.set(new UpdateChecker.Response(200,"["+next+","+current+"]"));
        clock.addAndGet(59_999);
        checker.checkAutomatically(game::add,"1.6.10");
        assert checker.state()==UpdateChecker.State.CURRENT;
        clock.incrementAndGet();
        checker.checkAutomatically(game::add,"1.6.10");
        game.poll(5,TimeUnit.SECONDS).run();
        assert "1.6.10".equals(checker.takeNotice()) && checker.takeNotice()==null;
        // A release for a different version of Minecraft cannot create a prompt or a polling loop.
        reply.set(new UpdateChecker.Response(200,"["+next+","+release("1.7.0",Platform.ID+"-1.7.0+mc26.4")+"]"));
        for (int i=0;i<2;i++) {
            clock.addAndGet(60_000);
            checker.checkAutomatically(game::add,"1.7.0");
            game.poll(5,TimeUnit.SECONDS).run();
            assert checker.takeNotice()==null;
        }
        clock.addAndGet(60_000);
        checker.checkAutomatically(game::add,"1.7.0");
        assert checker.state()==UpdateChecker.State.AVAILABLE;
        reply.set(new UpdateChecker.Response(429,null));
        checker.checkAutomatically(game::add,"1.7.1");
        game.poll(5,TimeUnit.SECONDS).run();
        clock.addAndGet(120_000);
        checker.checkAutomatically(game::add,"1.7.2");
        assert checker.state()==UpdateChecker.State.LIMITED && game.isEmpty();
        System.out.println("OK: fast release notices require compatible GitHub assets and respect rate limits");
    }
}
