package cz.lootcompass;

import com.google.gson.Gson;
import cz.lootcompass.Book.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Predicate;

final class GateCraftRoutes {
    private static final Map<String,String> FILES=Map.of(
        "minecraft:world_inferno_2","/assets/lootcompass/gatecraft-routes.json",
        "minecraft:world_chaos","/assets/lootcompass/gatecraft-chaos.json",
        "minecraft:world_mines","/assets/lootcompass/gatecraft-mining.json",
        Frost.WORLD,"/assets/lootcompass/gatecraft-frost.json");
    private static final Gson JSON=new Gson();
    private static final Map<String,List<Definition>> CACHE=new HashMap<>();
    private record Preset(String id,Route route,boolean chestStart) {}
    private record Pack(String dimension,List<Preset> presets) {}
    private record Point(int x,int y,int z,Kind kind,Trigger trigger) {
        Point(Spot s) {this(s.x,s.y,s.z,s.type(),s.trigger);}
    }
    private record Definition(String id,String name,boolean chestStart,Map<Point,Integer> index,String template) {}
    private record Match(Definition definition,Spot[] ordered) {}

    static boolean available(String address,String dimension) {
        return dimension!=null && FILES.containsKey(dimension) && isServer(address);
    }

    static boolean isServer(String address) {
        if (address==null) return false;
        String host=address.strip().toLowerCase(Locale.ROOT);
        int colon=host.lastIndexOf(':');
        if (colon>=0) {
            if (!host.substring(colon+1).matches("[0-9]{1,5}")) return false;
            host=host.substring(0,colon);
        }
        if (host.endsWith(".")) host=host.substring(0,host.length()-1);
        return host.equals("gatecraft.cz") || host.equals("gatecraft.eu")
                || host.endsWith(".gatecraft.cz") || host.endsWith(".gatecraft.eu");
    }

    // Personal waypoints may surround a complete preset. Only the canonical slots go online.
    private static Match match(Route route,String dimension) {
        if (route==null || dimension==null || !FILES.containsKey(dimension) ||
                route.rooms.stream().anyMatch(r->r.quick)) return null;
        try {
            Match matched=null;
            candidates: for (Definition p:definitions(dimension)) {
                if (p.index.size()>route.spots.size()) continue;
                Spot[] ordered=new Spot[p.index.size()];
                int count=0;
                for (Spot s:route.spots) {
                    Integer index=p.index.get(new Point(s));
                    if (index==null) continue;
                    if (ordered[index]!=null) continue candidates;
                    ordered[index]=s;
                    count++;
                }
                if (count!=ordered.length) continue;
                if (matched!=null) return null; // Ambiguous combination of two complete dungeons.
                matched=new Match(p,ordered);
            }
            return matched;
        } catch (IOException|RuntimeException ignored) {}
        return null;
    }

    // Scouting is pinned to bundled blocks, independent of personal routes and visit history.
    static List<Spot> bridges() {
        try {
            for (Definition p:definitions("minecraft:world_inferno_2")) if (p.id.equals("blazing-bridges")) {
                var spots=JSON.fromJson(p.template,Route.class).spots;
                if (spots.size()==20 && spots.stream().allMatch(s->s.type()==Kind.GLOW)) return List.copyOf(spots);
            }
        } catch (IOException|RuntimeException ignored) {}
        return List.of();
    }

    static List<Spot> required(Route route,String dimension) {
        Match match=match(route,dimension);
        return match==null?List.of():List.of(match.ordered);
    }

    static String identify(Route route,String dimension) {
        Match match=match(route,dimension);
        return match==null?null:match.definition.id;
    }

    static int spotNumber(Route route,String dimension,Spot spot) {
        if (spot==null) return 0;
        Match match=match(route,dimension);
        if (match==null) return route.spots.indexOf(spot)+1; // local routes cannot publish
        Integer index=match.definition.index.get(new Point(spot));
        return index!=null && match.ordered[index]==spot?index+1:0;
    }

    static boolean chestStart(Route route,String dimension) {
        if (route==null || route.startPoint!=null || route.finishPoint!=null) return false;
        Match match=match(route,dimension);
        return match!=null && match.definition.chestStart;
    }

    static boolean startsAt(Route route,String dimension,Predicate<Spot> opened) {
        if (route==null || route.startPoint!=null || route.finishPoint!=null) return false;
        Match match=match(route,dimension);
        return match!=null && match.definition.chestStart && Arrays.stream(match.ordered).anyMatch(opened);
    }

    // Public reports use the original 1-based position, never a player's local names or coordinates.
    static List<Integer> missing(Route route,String dimension,Predicate<Spot> obtained) {
        Match match=match(route,dimension);
        if (match==null) return List.of();
        List<Integer> result=new ArrayList<>();
        for (int i=0;i<match.ordered.length;i++) if (!obtained.test(match.ordered[i])) result.add(i+1);
        return List.copyOf(result);
    }

    private static synchronized List<Definition> definitions(String dimension) throws IOException {
        List<Definition> cached=CACHE.get(dimension);
        if (cached!=null) return cached;
        try (InputStream input=GateCraftRoutes.class.getResourceAsStream(FILES.get(dimension))) {
            if (input==null) throw new IOException("Missing GateCraft routes");
            Pack pack=JSON.fromJson(new InputStreamReader(input, StandardCharsets.UTF_8),Pack.class);
            if (pack==null || !dimension.equals(pack.dimension) || pack.presets==null)
                throw new IOException("Invalid GateCraft route pack");
            Set<String> ids=new HashSet<>();
            List<Definition> definitions=new ArrayList<>();
            for (Preset preset:pack.presets) {
                Route r=preset.route;
                if (preset.id==null || !ids.add(preset.id) || r.name.isBlank() || r.spots.isEmpty())
                    throw new IOException("Invalid route preset");
                if (preset.chestStart && (r.spots.stream().anyMatch(s->s.type()!=Kind.CHEST || s.trigger!=Trigger.OPEN) ||
                        r.startPoint!=null || r.finishPoint!=null))
                    throw new IOException("Invalid chest-start preset");
                Set<Integer> rooms=new HashSet<>();
                for (Room room:r.rooms) {
                    if (room.id<=0 || !rooms.add(room.id) || room.door==null)
                        throw new IOException("Invalid room entrance");
                }
                Map<Point,Integer> index=new HashMap<>();
                for (Spot spot:r.spots) {
                    if (spot.roomId!=0 && !rooms.contains(spot.roomId))
                        throw new IOException("Unknown room in route preset");
                    if (index.put(new Point(spot),index.size())!=null)
                        throw new IOException("Duplicate route spot");
                }
                definitions.add(new Definition(preset.id,r.name,preset.chestStart,Map.copyOf(index),JSON.toJson(r)));
            }
            List<Definition> result=List.copyOf(definitions);
            CACHE.put(dimension,result);
            return result;
        }
    }

    // Keep public chest numbers stable even if a player rearranged or grouped the old preset.
    private static void upgradeMaze(Route route,Definition preset) {
        if (route.spots.size()!=43 || route.rooms.stream().anyMatch(r->r.quick)) return;
        Point old=new Point(190,79,104,Kind.CHEST,Trigger.OPEN);
        Point corrected=new Point(-190,79,104,Kind.CHEST,Trigger.OPEN);
        BitSet seen=new BitSet(43);
        Spot chest14=null;
        for (Spot spot:route.spots) {
            Point point=new Point(spot);
            Integer index=preset.index.get(point.equals(old)?corrected:point);
            if (index==null || index>=43 || seen.get(index)) return;
            seen.set(index);
            if (index==13) chest14=spot;
        }
        Route template=JSON.fromJson(preset.template,Route.class);
        chest14.x=corrected.x;
        route.spots.addAll(template.spots.subList(43,45));
    }

    // When a later preset brings a suspended point back, restore the player's copy in route order.
    static void restoreSuspended(Route route,List<Spot> template) {
        if (route.suspendedSpots==null) return;
        var points=template.stream().map(Point::new).toList();
        for (var it=route.suspendedSpots.iterator();it.hasNext();) {
            Spot saved=it.next();
            int index=points.indexOf(new Point(saved));
            if (index<0 || route.exists(saved.x,saved.y,saved.z,null)) continue;
            int at=0;
            while (at<route.spots.size() && points.indexOf(new Point(route.spots.get(at)))<index) at++;
            saved.done=saved.unavailable=false;
            route.spots.add(at,saved);
            it.remove();
        }
        if (route.suspendedSpots.isEmpty()) route.suspendedSpots=null;
        route.linkRooms();
    }

    private static void upgradeWither(Route route,Definition preset,boolean before110,boolean before108) {
        Route template=JSON.fromJson(preset.template,Route.class);
        restoreSuspended(route,template.spots);
        if (route.spots.size()<preset.index.size() || route.rooms.stream().anyMatch(r->r.quick)) return;
        // Match by position and trigger. A renamed or regrouped chest keeps its identity.
        Set<Point> retired=new HashSet<>();
        if (before110) retired.add(new Point(-47,14,253,Kind.CHEST,Trigger.OPEN)); // Chest 8
        if (before108) retired.add(new Point(-45,17,254,Kind.CHEST,Trigger.OPEN)); // Chest 12
        retired.add(new Point(122,14,296,Kind.CHEST,Trigger.OPEN)); // Chest 81 is an Ender chest.
        Set<Point> suspended=new HashSet<>();
        if (before108 && template.suspendedSpots!=null)
            for (Spot spot:template.suspendedSpots) suspended.add(new Point(spot));
        Point before=new Point(176,15,200,Kind.CHEST,Trigger.OPEN); // Chest 82
        Point move=new Point(173,16,323,Kind.CHEST,Trigger.OPEN); // Chest 99
        Spot chest82=null,chest99=null;
        Set<Point> remaining=new HashSet<>(preset.index.keySet());
        Set<Point> found=new HashSet<>();
        for (Spot spot:route.spots) {
            Point point=new Point(spot);
            if (retired.contains(point) || suspended.contains(point)) {
                if (!found.add(point)) return;
            } else if (preset.index.containsKey(point) && !remaining.remove(point)) return;
            if (point.equals(before)) chest82=spot;
            if (point.equals(move)) chest99=spot;
        }
        if (!remaining.isEmpty()) return;
        for (var it=route.spots.iterator();it.hasNext();) {
            Spot spot=it.next();
            Point point=new Point(spot);
            if (!found.contains(point)) continue;
            if (suspended.contains(point)) {
                if (route.suspendedSpots==null) route.suspendedSpots=new ArrayList<>();
                route.suspendedSpots.add(spot);
            }
            it.remove();
        }
        // Move the existing object so custom names, assignments and visits survive the upgrade.
        if (chest99!=null && chest82!=null) {
            route.spots.remove(chest99);
            route.spots.add(route.spots.indexOf(chest82),chest99);
        }
        route.linkRooms();
    }

    // Return the number of additions. A consumed ID stays consumed after renames or deletion.
    static int install(Zone zone,String address,String dimension,boolean restore) throws IOException {
        if (!available(address,dimension)) return 0;
        int added=0;
        for (Definition preset:definitions(dimension)) {
            boolean fresh=zone.importedPresets.add(preset.id);
            // Record the revision even for new installs so later user deletions stay deleted.
            if (preset.id.equals("chaos-maze") && zone.importedPresets.add("chaos-maze@45") && !fresh)
                for (Route route:zone.routes) upgradeMaze(route,preset);
            if (preset.id.equals("wither-dungeon") && zone.importedPresets.add("wither-dungeon@"+preset.index.size())) {
                boolean before110=zone.importedPresets.add("wither-dungeon@110");
                boolean before108=zone.importedPresets.add("wither-dungeon@108");
                if (!fresh) for (Route route:zone.routes) upgradeWither(route,preset,before110,before108);
            }
            // Gates changed independently of the spot count. Respect later manual deletions.
            boolean bridges=preset.id.equals("blazing-bridges");
            // Only rename the old bundled route once. Preserve player names, progress and history.
            if (bridges && zone.importedPresets.add(preset.id+"@name") &&
                    zone.routes.stream().noneMatch(r->preset.name.equalsIgnoreCase(r.name))) {
                for (Route route:zone.routes) {
                    if ("Blazing Bridges".equals(route.name) && preset.id.equals(identify(route,dimension))) {
                        route.name=preset.name;
                        break;
                    }
                }
            }
            if ((bridges || preset.id.equals("wither-dungeon")) && zone.importedPresets.add(preset.id+"@start")) {
                for (Route route:zone.routes) {
                    if (route.startPoint!=null || (bridges && route.finishPoint!=null)) continue;
                    if (!preset.id.equals(identify(route,dimension))) continue;
                    Route template=JSON.fromJson(preset.template,Route.class);
                    route.startPoint=template.startPoint;
                    if (bridges) route.finishPoint=template.finishPoint;
                }
            }
            if (!fresh && !restore) continue;
            if (zone.routes.stream().anyMatch(r->r.name.equalsIgnoreCase(preset.name) ||
                    (!restore && preset.id.equals(identify(r,dimension))))) continue;
            // Every save owns a separate graph, including room membership and progress.
            Route addedRoute=JSON.fromJson(preset.template,Route.class);
            addedRoute.linkRooms();
            zone.routes.add(addedRoute);
            added++;
        }
        return added;
    }
}
