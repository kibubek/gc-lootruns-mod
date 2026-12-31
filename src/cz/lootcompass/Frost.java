package cz.lootcompass;

import java.util.*;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** Client-thread state for the one rotating Snowy Land event. No raw text leaves the client. */
final class Frost {
    static final String WORLD="minecraft:world_christmas";
    record Event(String type,int x,int y,int z,long at,Long defeatedAt) {}
    record Announcement(String kind,String type,int x,int y,int z,long at) {}
    record Chest(int dx,int dy,int dz,String state) {}
    record Check(String kind,long spawnAt,long at,String state,List<Chest> chests) {}
    interface Sink {void record(String state,BlockPos chest);}
    private static final String XYZ="(-?\\d{1,8}),\\s*(-?\\d{1,3}),\\s*(-?\\d{1,8}) in Snowy Land";
    private static final Map<String,Pattern> SPAWNS=Map.of(
        "elsa",Pattern.compile("\\[Grandfather Elsa] Frost chills down your spine as Grandfather Elsa appears at "+XYZ+"\\.?"),
        "pine",Pattern.compile("\\[Pine [mM]onster] Weird pine tree named Pine Monster appeared at "+XYZ+"\\.?"),
        "tree",Pattern.compile("\\[Christmas Tree] Christmas tree appeared at "+XYZ+" go there and collected the christmas presents[.!]?"),
        "nicholas",Pattern.compile("\\[Saint Nicholas] Merry Christmas! Visit Saint Nicholas for special holiday deals at "+XYZ+"\\.?"));
    private static String clean(String line) {
        return line.replaceAll("(?i)§[0-9a-fk-orx]","").replace('\u00a0',' ').strip().replaceAll("\\s+"," ");
    }
    static Announcement parse(String line,long at) {
        if (line==null || line.length()>300 || !line.contains("Snowy")) return null;
        String text=clean(line);
        for (var entry:SPAWNS.entrySet()) {
            var match=entry.getValue().matcher(text);
            if (!match.matches()) continue;
            int x=Integer.parseInt(match.group(1)),y=Integer.parseInt(match.group(2)),z=Integer.parseInt(match.group(3));
            if (Math.abs(x)<30_000_000 && y>=-64 && y<320 && Math.abs(z)<30_000_000)
                return new Announcement("frost",entry.getKey(),x,y,z,at);
        }
        return null;
    }
    static boolean reward(String line,Event event,BlockPos player) {
        if (event==null || event.defeatedAt!=null || player==null || !FrostScout.near(event,player) ||
                line==null || line.length()>512 || !line.contains("Reward")) return false;
        String title=switch (event.type) {
            case "elsa" -> "[Christmas Warden Boss]";
            case "pine" -> "[Pine Monster Boss]";
            default -> null;
        };
        String text=clean(line.replace("\\n"," "));
        return title!=null && text.startsWith(title+" Reward -> ") && text.contains("Christmas Tickets");
    }

    final FrostScout scout=new FrostScout();
    private Announcement pending;
    private Event active;
    private final Map<BlockPos,String> chests=new LinkedHashMap<>();
    private String mob;
    private long observedAt,nextAlive,nextUpload;
    private boolean sending;
    private int generation;

    void system(String line,BlockPos frostPlayer,TrackerLog log) {
        var spawn=parse(line,System.currentTimeMillis());
        if (spawn!=null) {
            pending=spawn;
            use(null);
            log.event("Frost announcement "+spawn.type+" at "+spawn.x+", "+spawn.y+", "+spawn.z);
        } else if (reward(line,active,frostPlayer)) record("defeated",null);
    }
    void disconnect() {
        pending=null;
        use(null);
    }
    private void use(Event event) {
        generation++;
        scout.reset();
        active=event;
        nextAlive=nextUpload=observedAt=0;
        sending=false;
        mob=null;
        chests.clear();
    }
    void record(String state,BlockPos chest) {
        if (active==null || active.defeatedAt!=null) return;
        long now=System.currentTimeMillis();
        if (chest!=null) {
            if (!FrostScout.atTree(active,chest) || "found".equals(state) && chests.containsKey(chest)) return;
            chests.put(chest.immutable(),state);
        } else {
            if ("defeated".equals(mob) || (now<nextAlive && !"defeated".equals(state))) return;
            mob=state;
            nextAlive=now+20_000;
        }
        observedAt=now;
    }
    void tick(Minecraft mc,boolean inFrost,Community community,TrackerLog log) {
        long now=System.currentTimeMillis();
        if (pending!=null && now-pending.at>75_000) pending=null;
        if (pending!=null) {
            // Use the tracker clock, including when a spawn arrived before the first poll.
            // A short delay coalesces rapid duplicate announcements.
            if (community.supportsFrost() && !sending && now>=nextUpload && now-pending.at>=500) {
                var spawn=pending;
                var message=new Announcement(spawn.kind,spawn.type,spawn.x,spawn.y,spawn.z,
                        community.trackerNow()-Math.max(0,now-spawn.at));
                int token=generation;
                sending=true;
                nextUpload=now+5000;
                community.frost(message).thenAcceptAsync(state->{
                    log.result("frost announcement",state);
                    if (generation!=token) return;
                    sending=false;
                    if ("observed".equals(state) || "conflict".equals(state)) {
                        pending=null;
                        community.refreshFrost();
                    }
                },community.gameThread());
            }
            return;
        }
        if (community.supportsFrost()) {
            var reported=community.frostEvent();
            if (!Objects.equals(active,reported)) use(reported);
        }
        if (active==null || active.defeatedAt!=null) return;
        if (inFrost) scout.tick(mc,active,this::record);
        if (!sending && observedAt!=0 && community.supportsFrost() && now>=nextUpload) flush(community,log,now);
    }
    private void flush(Community community,TrackerLog log,long now) {
        long age=Math.max(0,now-observedAt);
        if (age>75_000) {
            chests.clear();
            mob=null;
            observedAt=0;
            return;
        }
        var batch=Map.copyOf(chests);
        var signal=mob;
        var points=batch.isEmpty()?null:batch.entrySet().stream().map(e->{
            var pos=e.getKey();
            return new Chest(pos.getX()-active.x,pos.getY()-active.y,pos.getZ()-active.z,e.getValue());
        }).toList();
        var check=new Check("frost-check",active.at,Math.max(active.at,community.trackerNow()-age),signal,points);
        int token=generation;
        sending=true;
        nextUpload=now+2500;
        log.event("Frost check "+active.type+" "+(signal==null?batch.size()+" copper chests":signal));
        community.frost(check).thenAcceptAsync(state->{
            log.result("frost check",state);
            if (generation!=token) return;
            sending=false;
            if ("conflict".equals(state)) {
                use(null);
                community.refreshFrost();
            } else if ("observed".equals(state)) {
                // Preserve discoveries and changes made while this batch was in flight.
                batch.forEach((pos,value)->chests.remove(pos,value));
                if (Objects.equals(signal,mob)) mob=null;
                if (chests.isEmpty() && mob==null) observedAt=0;
                if ("defeated".equals(signal)) community.refreshFrost();
            }
        },community.gameThread());
    }
}
