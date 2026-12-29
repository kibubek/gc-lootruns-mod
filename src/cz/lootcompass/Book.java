package cz.lootcompass;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

final class Book {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    Map<String, Zone> zones = new LinkedHashMap<>();
    int hud;
    HudLayout hudLayout;
    boolean showAllPins;
    boolean disableUpdateChecks;
    boolean verboseLogging;
    boolean manualReports, muteFanfare, anonymousShare, shareDrops;
    // Missing choices are preselected in the form only. Sharing waits for Save choice.
    Boolean autoShare, shareContents;
    String shareAlias;
    boolean choseSharing(String alias) {return autoShare!=null && Objects.equals(shareAlias,alias);}
    boolean sharesDrops(String alias) {return shareDrops && !alias.isEmpty() && choseSharing(alias);}
    boolean needsSharingChoice(String alias) {return !choseSharing(alias) || shareContents==null;}
    boolean suggestsContents(String alias) {return !choseSharing(alias) || !Boolean.FALSE.equals(shareContents);}
    boolean sharesContents(String alias) {return Boolean.TRUE.equals(shareContents) && !alias.isEmpty() && choseSharing(alias);}
    boolean publishAutomatically(String alias) {
        return !alias.isEmpty() && choseSharing(alias) && Boolean.TRUE.equals(autoShare);
    }

    static final class Zone {
        List<Route> routes = new ArrayList<>();
        // Automatic only. Never select this as a normal route or send a timer.
        Route bossLoot;
        Set<String> importedPresets = new LinkedHashSet<>();
        int selected;
        Route route() { return routes.isEmpty() ? null : routes.get(selected); }
        Route create(String name) {
            Route r = new Route();
            r.name = name;
            selected = routes.size();
            routes.add(r);
            return r;
        }
    }

    static final class Route {
        static final int HISTORY_LIMIT=10;
        String name;
        List<Spot> spots = new ArrayList<>();
        // Keep the player's names and room assignments while a preset spot is disabled.
        List<Spot> suspendedSpots;
        List<Room> rooms = new ArrayList<>();
        Map<String,Integer> loot = new LinkedHashMap<>();
        List<Drop> drops = new ArrayList<>();
        Map<String,Appearance> images = new HashMap<>();
        List<Report> history = new ArrayList<>();
        List<Leg> legs = new ArrayList<>();
        long trailOffset;
        boolean auto;
        Spot startPoint, finishPoint;
        boolean finished;
        transient Evidence evidence;
        long ticks;
        Room room(int id) {
            if (id!=0) for (Room r:rooms) if (r.id==id) return r;
            return null;
        }
        Room createRoom(String name,int x,int y,int z,boolean quick) {
            Room r=new Room();
            r.id=rooms.stream().mapToInt(room->room.id).max().orElse(0)+1;
            r.door=new Spot(name,x,y,z);
            r.quick=quick;
            rooms.add(r);
            return r;
        }
        String nextRoomName() {
            int n=1;
            Set<String> names=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (Room r:rooms) names.add(r.door.name);
            while (names.contains("Room "+n)) n++;
            return "Room "+n;
        }
        void linkRooms() {
            for (Room r:rooms) r.members.clear();
            for (Spot s:spots) {
                s.owner=room(s.roomId);
                if (s.owner==null) s.roomId=0;
                else s.owner.members.add(s);
            }
        }
        void assign(Room r,Set<Spot> selection) {
            for (Spot s:spots) {
                if (selection.contains(s)) s.roomId=r.id;
                else if (s.roomId==r.id) s.roomId=0;
            }
            linkRooms();
        }
        void ungroup(Room r) {
            rooms.remove(r);
            linkRooms();
        }
        boolean hasTarget() { return total()>0 || finishPoint!=null; }
        int total() {
            int n=spots.size();
            for (Room r:rooms) if (r.quick) n+=1-r.members.size();
            return n;
        }
        int done() {
            int n = 0;
            for (Spot s : spots) if (s.done && (s.owner==null || !s.owner.quick)) n++;
            for (Room r:rooms) if (r.quick && r.confirmed) n++;
            return n;
        }
        boolean complete() { return total()>0 && done()==total(); }
        boolean readyToFinish() {
            return evidence!=null && evidence.route!=null?evidence.complete():complete();
        }
        boolean hasProgress() {
            return !finished && (ticks>0 || done()>0 || !loot.isEmpty() || !legs.isEmpty());
        }
        void begin(boolean resume,String presetDimension) {
            if (!resume || finished) reset();
            // A pre-upgrade checkpoint has totals but no reliable source information.
            if (drops.isEmpty()) loot.forEach((key,count)->recordDrop(0,key,count));
            if (evidence==null) {
                if (legs.isEmpty()) trailOffset=ticks;
                evidence=new Evidence(this,presetDimension);
            }
            for (Spot s:spots) s.inside=false;
        }
        void recordDrop(int spotNumber,String key,int count) {
            if (count<=0) return;
            String display=key.substring(key.indexOf('|')+1);
            Appearance appearance=images.get(key);
            int color=appearance==null?0xffffff:appearance.glow()&0xffffff;
            for (int i=0;i<drops.size();i++) {
                Drop old=drops.get(i);
                if (old.spot()==spotNumber && old.color()==color && old.name().equals(display)) {
                    drops.set(i,new Drop(spotNumber,display,old.count()+count,color));
                    return;
                }
            }
            drops.add(new Drop(spotNumber,display,count,color));
        }
        boolean loop() {
            Spot a=startPoint,b=finishPoint;
            return a!=null && b!=null && a.x==b.x && a.y==b.y && a.z==b.z;
        }
        Room entrance(Spot s) {
            for (Room r:rooms) if (r.door==s) return r;
            return null;
        }
        Spot nearest(double x, double y, double z) {
            return nearest(x,y,z,null);
        }
        Spot nearest(double x, double y, double z,Room active) {
            if (active==null && !rooms.isEmpty()) return nextStage();
            if (active!=null && active.quick) return active.confirmed?null:active.door;
            Spot best = null;
            double min = Double.POSITIVE_INFINITY;
            for (Spot s : active==null?spots:active.members) {
                if (s.done || s.owner!=active) continue;
                double d = s.distanceSq(x,y,z);
                if (d < min) { best = s; min = d; }
            }
            return best;
        }
        // A room occupies the position of its first recorded spot. Standalone
        // chests between rooms retain their place, even when a later door is closer.
        Spot nextStage() {
            for (Spot s:spots) {
                if (s.owner==null) {
                    if (!s.done) return s;
                } else if (s.owner.members.getFirst()==s && s.owner.pending()) return s.owner.door;
            }
            for (Room room:rooms) if (room.members.isEmpty() && room.pending()) return room.door;
            return null;
        }
        boolean exists(int x, int y, int z, Spot except) {
            for (Spot s : spots) if (s != except && x == s.x && y == s.y && z == s.z) return true;
            return false;
        }
        void visit(String point) {
            Leg last=legs.isEmpty()?null:legs.getLast();
            String origin=last!=null?last.to():(trailOffset>0?"Resume":"Start");
            long since=last!=null?last.at():trailOffset;
            legs.add(new Leg(origin,point,Math.max(0,ticks-since),ticks));
        }
        private List<String> layout() {
            List<String> keys=new ArrayList<>(rooms.size()+spots.size());
            for (Room room:rooms) keys.add(room.id+"/"+room.quick+"/"+room.door.coords());
            for (Spot s:spots) keys.add(s.roomId+"/"+s.type()+"/"+s.trigger+"/"+s.coords());
            return keys;
        }
        private Checkpoint checkpoint() {
            StringBuilder marks=new StringBuilder();
            for (Spot s:spots) marks.append((s.done?1:0)+(s.unavailable?2:0));
            return new Checkpoint(layout(),marks.toString(),trailOffset);
        }
        boolean canResume(Report report) {
            Checkpoint c=report.checkpoint();
            return c!=null && c.marks().length()==spots.size() && c.layout().equals(layout())
                    && report.rooms().size()==rooms.size();
        }
        boolean restore(Report report) {
            if (!canResume(report) || !history.remove(report)) return false;
            reset(); // Keep the attempt we are switching away from, too.
            Checkpoint c=report.checkpoint();
            ticks=report.ticks();
            legs=new ArrayList<>(report.legs());
            trailOffset=c.trailOffset();
            loot.putAll(report.loot());
            drops.addAll(report.drops());
            images.putAll(report.images());
            for (int i=0;i<spots.size();i++) {
                Spot s=spots.get(i);
                int flags=c.marks().charAt(i)-'0';
                s.done=(flags&1)!=0;
                s.unavailable=(flags&2)!=0;
            }
            for (int i=0;i<rooms.size();i++) {
                Room room=rooms.get(i);
                RoomResult old=report.rooms().get(i);
                room.ticks=old.ticks();
                room.loot.putAll(old.loot());
                room.confirmed=room.quick && old.done()==1;
            }
            return true;
        }
        private void archive(boolean finishedAtEnd,boolean early,BossShare boss) {
            int n = done();
            List<RoomResult> details=rooms.stream().filter(r->!finishedAtEnd || r.total()>0 || r.ticks>0 || !r.loot.isEmpty())
                    .map(r->new RoomResult(r.door.name,r.quick,r.done(),r.total(),r.ticks,new LinkedHashMap<>(r.loot))).toList();
            history.add(0, new Report(System.currentTimeMillis(), n, total(), new LinkedHashMap<>(loot),ticks,Map.copyOf(images),details,
                    !finishedAtEnd || evidence==null?null:early?evidence.partial(this):evidence.result(this),List.copyOf(legs),
                    finishedAtEnd?null:checkpoint(),drops,boss));
            if (history.size() > HISTORY_LIMIT) history.removeLast();
        }
        void finish() {finish(false);}
        void finish(boolean early) {finish(early,null);}
        void finish(boolean early,BossShare boss) {
            if (!finished) {
                if (evidence!=null || !legs.isEmpty()) visit(early?"Ended early":"Finish");
                archive(true,early,boss);
            }
            finished=true;
        }
        void reset() {
            if (hasProgress()) archive(false,false,null);
            finished=false;
            ticks=0;
            legs.clear();
            trailOffset=0;
            images=new HashMap<>();
            loot = new LinkedHashMap<>();
            drops = new ArrayList<>();
            evidence=null;
            for (Spot s : spots) {s.done = false; s.unavailable=false; s.inside=false;}
            for (Room r:rooms) { r.ticks=0; r.loot.clear(); r.confirmed=false; }
        }
    }
    static final class Room {
        int id;
        Spot door;
        boolean quick,confirmed;
        long ticks;
        Map<String,Integer> loot=new LinkedHashMap<>();
        transient final List<Spot> members=new ArrayList<>();
        int total() { return quick?1:members.size(); }
        int done() {
            if (quick) return confirmed?1:0;
            int n=0;
            for (Spot s:members) if (s.done) n++;
            return n;
        }
        boolean pending() { return done()<total(); }
        String progress() {return done()+"/"+total();}
        record Count(Kind kind, int taken, int total) {}
        List<Count> breakdown() {
            int[] counts=new int[Kind.values().length],taken=new int[counts.length];
            for (Spot s:members) {
                int k=s.type().ordinal();
                counts[k]++;
                if (s.done) taken[k]++;
            }
            List<Count> rows=new ArrayList<>(counts.length);
            for (Kind k:Kind.values()) {
                int i=k.ordinal();
                if (counts[i]>0) rows.add(new Count(k,taken[i],counts[i]));
            }
            return rows;
        }
        // The game has no concept of a dungeon room. Derive a padded box from the recorded points.
        boolean nearby(int x,int y,int z) {
            int x0=door.x,x1=x0,y0=door.y,y1=y0,z0=door.z,z1=z0;
            for (Spot s:members) {
                x0=Math.min(x0,s.x); x1=Math.max(x1,s.x);
                y0=Math.min(y0,s.y); y1=Math.max(y1,s.y);
                z0=Math.min(z0,s.z); z1=Math.max(z1,s.z);
            }
            int margin=members.isEmpty()?16:4;
            return x>=x0-margin && x<=x1+margin && z>=z0-margin && z<=z1+margin
                    && y>=y0-(members.isEmpty()?6:3) && y<=y1+(members.isEmpty()?6:3);
        }
    }
    // One position for all routes. Changing the selection doesn't create a second entry.
    static final class Gates {
        enum Action { NONE, START, FINISH }
        private int lastX,lastY,lastZ;
        private boolean sampled;
        private Spot waitingForSpots;
        void reset() {
            sampled=false;
            waitingForSpots=null;
        }
        // A manual start, Resume, pause or stop in a gate requires leaving it before re-entry.
        void occupy(int x,int y,int z) {
            lastX=x;lastY=y;lastZ=z;
            sampled=true;
            waitingForSpots=null;
        }
        private boolean entering(Spot gate,int x,int y,int z) {
            return gate!=null && gate.contains(x,y,z) && (!sampled || !gate.contains(lastX,lastY,lastZ));
        }
        Action update(Zone zone,Route running,int x,int y,int z,boolean enabled) {
            if (!enabled) return Action.NONE;
            if (running!=null) return update(running,x,y,z,true,true);
            // As with chest starts, prefer the selection when multiple routes share an entrance.
            for (int i=0;i<zone.routes.size();i++) {
                int index=(zone.selected+i)%zone.routes.size();
                Route candidate=zone.routes.get(index);
                if (entering(candidate.startPoint,x,y,z) && candidate.hasTarget()) {
                    zone.selected=index;
                    occupy(x,y,z);
                    return Action.START;
                }
            }
            occupy(x,y,z);
            return Action.NONE;
        }
        Action update(Route r, int x, int y, int z, boolean active, boolean enabled) {
            if (!enabled) return Action.NONE;
            Spot b=r.finishPoint;
            boolean inB=b!=null && b.contains(x,y,z);
            boolean enteringA=entering(r.startPoint,x,y,z);
            boolean finish=active && inB && (waitingForSpots==b || sampled && entering(b,x,y,z));
            occupy(x,y,z);
            // Only a real entry arms the finish. Starting a loop inside this same zone is not a return.
            if (finish) {
                // Wither's final chest is in the finish zone. Wait for it unless the dungeon was empty.
                if (!r.loop() && r.evidence!=null && r.evidence.route!=null && !r.readyToFinish()
                        && !r.evidence.alreadyLooted(r) && r.evidence.required.stream().anyMatch(s->!s.done && b.contains(s.x,s.y,s.z)))
                    waitingForSpots=b;
                else return Action.FINISH;
            }
            if (enteringA && r.hasTarget() && (!active || !inB)) return Action.START;
            return Action.NONE;
        }
    }
    record Appearance(String data, int glow) {}
    record RoomResult(String name,boolean quick,int done,int total,long ticks,Map<String,Integer> loot) {}
    record Leg(String from,String to,long ticks,long at) {}
    record Checkpoint(List<String> layout,String marks,long trailOffset) {}
    // 0 is an uncertain source. Scores use only the preset's original one-based spot numbers.
    record Drop(int spot,String name,int count,int color) {}
    record Report(long time, int done, int total, Map<String,Integer> loot,long ticks,Map<String,Appearance> images,List<RoomResult> rooms,Evidence.Result status,List<Leg> legs,Checkpoint checkpoint,List<Drop> drops,BossShare boss) {
        Report(long time,int done,int total,Map<String,Integer> loot,long ticks,Map<String,Appearance> images,List<RoomResult> rooms,Evidence.Result status,List<Leg> legs,Checkpoint checkpoint,List<Drop> drops) {
            this(time,done,total,loot,ticks,images,rooms,status,legs,checkpoint,drops,null);
        }
        Report(long time,int done,int total,Map<String,Integer> loot,long ticks,Map<String,Appearance> images,List<RoomResult> rooms,Evidence.Result status,List<Leg> legs,Checkpoint checkpoint) {
            this(time,done,total,loot,ticks,images,rooms,status,legs,checkpoint,List.of());
        }
        boolean alreadyLooted() {return status!=null && status.alreadyLooted;}
        boolean partial() {return status!=null && status.partial;}
        Report {
            if (images==null) images=Map.of();
            if (rooms==null) rooms=List.of();
            legs=legs==null?List.of():List.copyOf(legs);
            drops=drops==null?List.of():List.copyOf(drops);
        }
    }
    enum Kind {
        BARREL("Barrel","Barrels"), CHEST("Chest","Chests"), GLOW("Glowstone","Glowstone"), OTHER("Spot","Other");
        final String label,category;
        Kind(String label,String category) {this.label=label;this.category=category;}
    }
    enum Trigger {
        NORMAL("Standard", "Mark manually or use Auto on the route."),
        ENTRY("5×5×3 zone", "Enter the zone to mark the spot complete."),
        CLICK("Right-click", "Right-click the saved block."),
        OPEN("Open", "Open the chest or barrel to mark it complete.");
        final String title, hint;
        Trigger(String title, String hint) { this.title=title; this.hint=hint; }
        Trigger next() { return values()[(ordinal()+1)%values().length]; }
    }
    static final class Spot {
        String name;
        int x,y,z;
        boolean done,unavailable;
        Trigger trigger = Trigger.NORMAL;
        Kind kind;
        int roomId;
        transient Room owner;
        Kind type() {
            if (kind!=null) return kind;
            if (name.startsWith("Chest ") || name.startsWith("Truhla ")) return Kind.CHEST;
            if (name.startsWith("Barrel ") || name.startsWith("Barel ")) return Kind.BARREL;
            if (name.startsWith("Glowstone ")) return Kind.GLOW;
            return Kind.OTHER;
        }
        transient boolean inside;
        boolean contains(int px,int py,int pz) {
            return Math.abs(x-px)<=2 && Math.abs(z-pz)<=2 && Math.abs(y-py)<=1;
        }
        boolean entered(int px,int py,int pz) {
            boolean wasInside = inside;
            inside = contains(px,py,pz);
            return trigger==Trigger.ENTRY && !done && !wasInside && inside;
        }
        Spot(String name, int x, int y, int z) {
            this.name = name; this.x = x; this.y = y; this.z = z;
        }
        double distanceSq(double px, double py, double pz) {
            double dx = x + .5 - px, dy = y - py, dz = z + .5 - pz;
            return dx*dx + dy*dy + dz*dz;
        }
        String coords() { return x + "  " + y + "  " + z; }
    }

    static int gain(Map<String,Integer> before, Map<String,Integer> now, Map<String,Integer> tally) {
        return gain(before,now,tally,null);
    }
    static int gain(Map<String,Integer> before, Map<String,Integer> now, Map<String,Integer> tally, Room room) {
        int added = 0;
        for (var item : now.entrySet()) {
            int delta = item.getValue() - before.getOrDefault(item.getKey(),0);
            if (delta > 0) {
                tally.merge(item.getKey(),delta,Integer::sum);
                if (room!=null) room.loot.merge(item.getKey(),delta,Integer::sum);
                added += delta;
            }
        }
        return added;
    }

    static Book read(Path path) throws IOException {
        if (Files.notExists(path)) return new Book();
        Book b = JSON.fromJson(Files.readString(path),Book.class);
        if (b == null || b.zones == null) throw new IOException("Missing dimension list");
        for (Zone z : b.zones.values()) {
            if (!z.routes.isEmpty()) z.route();
            for (Route r : z.routes) {
                Objects.requireNonNull(r.name);
                Objects.requireNonNull(r.loot);
                for (Room room:r.rooms) Objects.requireNonNull(room.door);
                r.linkRooms();
                for (Report report : r.history) Objects.requireNonNull(report.loot);
                for (Spot s : r.spots) {
                    Objects.requireNonNull(s.name);
                    if (s.trigger==null) s.trigger=Trigger.NORMAL;
                }
            }
        }
        return b;
    }
    void save(Path path) throws IOException {
        Files.createDirectories(path.getParent());
        Path tmp = Files.createTempFile(path.getParent(), "lootcompass-", ".tmp");
        try {
            Files.writeString(tmp, JSON.toJson(this));
            if (Files.isRegularFile(path))
                Files.copy(path,path.resolveSibling(path.getFileName()+".bak"),StandardCopyOption.REPLACE_EXISTING);
            try {
                Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING);
            }
        } finally { Files.deleteIfExists(tmp); }
    }
}
